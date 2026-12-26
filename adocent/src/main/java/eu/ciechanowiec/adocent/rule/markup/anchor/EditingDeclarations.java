package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Complete authored declarations that identify both the edited section and the controlled guideline.
 *
 * <p>Reference identity stays with the markup facts that establish it. The prose rule receives only
 * findings, without a second resolver or access to an expanded public reference model.
 *
 * @param parsed the input whose native contexts and reference targets have been assessed
 */
public record EditingDeclarations(ParsedDocument parsed) {

    private static final Pattern ENDING = Pattern.compile("\\.\\s*");

    /**
     * Reports only complete declarations with intact authored context and established target identity.
     *
     * @return advice at the editing verb, without a replacement that would remove subject matter
     */
    public List<Finding> findings() {
        EditingTargets targets = new EditingTargets(this.parsed());
        DocumentSource masked = new AuthorWording(this.parsed()).masked();
        DeclarationForm form = DeclarationForm.of(this.parsed().document().language());
        String message = WordingCatalog.carried().text(
            ProseSentenceMessage.EDITING_COMMENTARY, this.parsed().document().language()
        );
        return new ReferenceParagraphs(this.parsed()).all().stream()
            .filter(paragraph -> complete(paragraph, form))
            .filter(paragraph -> targets.current(paragraph.references().getFirst()))
            .filter(paragraph -> targets.guideline(paragraph.references().getLast()))
            .filter(paragraph -> intact(paragraph, masked))
            .map(paragraph -> found(paragraph, form, message))
            .toList();
    }

    private static Finding found(ReferenceParagraph paragraph, DeclarationForm form, String message) {
        String text = paragraph.fragment().raw();
        Matcher opening = form.opening().matcher(text.substring(0, paragraph.references().getFirst().start()));
        int start = opening.matches() ? opening.start("verb") : 0;
        int end = opening.matches() ? opening.end("verb") : 0;
        return new Finding(
            paragraph.fragment().spanOf(start, end), message, Optional.empty()
        );
    }

    private static boolean complete(ReferenceParagraph paragraph, DeclarationForm form) {
        List<CrossReference> references = paragraph.references();
        String text = paragraph.fragment().raw();
        return paired(references) && labels(references, form) && structure(text, references, form);
    }

    private static boolean paired(List<CrossReference> references) {
        return references.size() == 2 && references.stream().allMatch(CrossReference::macro);
    }

    private static boolean labels(List<CrossReference> references, DeclarationForm form) {
        return form.sectionLabel().matcher(references.getFirst().text()).matches()
            && form.guideLabel().matcher(references.getLast().text()).matches();
    }

    private static boolean structure(String text, List<CrossReference> references, DeclarationForm form) {
        return form.opening().matcher(text.substring(0, references.getFirst().start())).matches()
            && form.relation().matcher(text.substring(references.getFirst().end(), references.getLast().start()))
                .matches()
            && ENDING.matcher(text.substring(references.getLast().end())).matches();
    }

    private static boolean intact(ReferenceParagraph paragraph, DocumentSource masked) {
        SourceFragment fragment = paragraph.fragment();
        String wording = new SourceFragment(
            masked, fragment.firstLine(), fragment.firstColumn(), fragment.lineCount(), fragment.lastColumn()
        ).raw();
        String original = fragment.raw();
        String expected = new ReferenceNaming(original).blanked();
        StringBuilder comparable = new StringBuilder(wording);
        paragraph.references().forEach(
            reference -> IntStream.range(reference.start(), reference.end())
                .filter(index -> original.charAt(index) != expected.charAt(index))
                .forEach(index -> comparable.setCharAt(index, expected.charAt(index)))
        );
        return expected.contentEquals(comparable);
    }
}
