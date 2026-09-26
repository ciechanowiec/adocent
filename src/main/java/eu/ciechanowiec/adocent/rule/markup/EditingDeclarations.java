package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.CrossReference;
import eu.ciechanowiec.adocent.document.ReferenceNaming;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.util.List;
import java.util.Optional;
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

    private static final Pattern OPENING = Pattern.compile("\\s*I(?:'ll| will)\\s+edit\\s+the\\s+");

    private static final Pattern RELATION = Pattern.compile("\\s+section\\s+to\\s+follow\\s+");

    private static final Pattern ENDING = Pattern.compile("\\.\\s*");

    private static final Pattern SECTION_LABEL = Pattern.compile("[A-Za-z]+(?:\\s+[A-Za-z]+)*");

    private static final Pattern GUIDE_LABEL = Pattern.compile("the\\s+(?:writing\\s+)?guideline");

    /**
     * Reports only complete declarations with intact authored context and established target identity.
     *
     * @return advice at the editing verb, without a replacement that would remove subject matter
     */
    public List<Finding> findings() {
        EditingTargets targets = new EditingTargets(this.parsed());
        DocumentSource masked = new AuthorWording(this.parsed()).masked();
        return new ReferenceParagraphs(this.parsed()).all().stream()
            .filter(EditingDeclarations::complete)
            .filter(paragraph -> targets.current(paragraph.references().getFirst()))
            .filter(paragraph -> targets.guideline(paragraph.references().getLast()))
            .filter(paragraph -> intact(paragraph, masked))
            .map(
                paragraph -> new Finding(
                    paragraph.fragment().spanOf(
                        paragraph.fragment().raw().indexOf("edit"), paragraph.fragment().raw().indexOf("edit") + 4
                    ), "Remove the commentary about editing this section to apply the writing guideline",
                    Optional.empty()
                )
            ).toList();
    }

    private static boolean complete(ReferenceParagraph paragraph) {
        List<CrossReference> references = paragraph.references();
        String text = paragraph.fragment().raw();
        return paired(references) && labels(references) && structure(text, references);
    }

    private static boolean paired(List<CrossReference> references) {
        return references.size() == 2 && references.stream().allMatch(CrossReference::macro);
    }

    private static boolean labels(List<CrossReference> references) {
        return SECTION_LABEL.matcher(references.getFirst().text()).matches()
            && GUIDE_LABEL.matcher(references.getLast().text()).matches();
    }

    private static boolean structure(String text, List<CrossReference> references) {
        return OPENING.matcher(text.substring(0, references.getFirst().start())).matches()
            && RELATION.matcher(text.substring(references.getFirst().end(), references.getLast().start())).matches()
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
