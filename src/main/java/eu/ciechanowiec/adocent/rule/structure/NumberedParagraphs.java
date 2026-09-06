package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.SequencedCollection;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Rejects a plain paragraph in a section body that holds two or more paragraphs.
 *
 * <p>Numbering makes a paragraph an addressable unit, so a body of several paragraphs numbers all of
 * them and a body of one paragraph numbers none. The sentence that introduces a list is the one
 * exception: it ends in a colon and the list follows it directly, and the writing guideline requires
 * that sentence to precede its list as prose, so numbering it would break the very list it opens. A
 * section may also open with one plain, terminated introductory paragraph when every paragraph
 * after it is numbered. The introduction orients the reader before the addressable units rather than
 * standing as another unit among them.
 */
record NumberedParagraphs() implements BuiltInCheck {

    private static final int SEVERAL = 2;

    private static final String LEAD_IN = ":";

    private static final Set<String> TERMINATION = Set.of(".", "!", "?");

    @Override
    public RuleId id() {
        return StructureReading.rule("NumberedParagraphs");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new StructureReading(document).bodies().stream()
            .flatMap(body -> plain(new SectionParagraphs(body).all()).stream())
            .toList();
    }

    private static List<Finding> plain(List<List<StructureLine>> paragraphs) {
        return paragraphs.size() < SEVERAL
            ? List.of()
            : IntStream.range(0, paragraphs.size())
                .filter(at -> !numbered(paragraphs.get(at)))
                .filter(at -> !leadIn(paragraphs, at))
                .filter(at -> !introduction(paragraphs, at))
                .mapToObj(at -> finding(paragraphs.get(at), paragraphs.size()))
                .toList();
    }

    /*
     * A callout item carries its number in the block it annotates rather than in a marker of its
     * own, so it is already the addressable unit that numbering is asked for, and reading it as a
     * plain paragraph would ask an author to number what the document numbers twice over.
     */
    private static boolean numbered(List<StructureLine> paragraph) {
        StructureLine opening = paragraph.getFirst();
        return new ListMarker(opening).written().isPresent()
            || new CalloutMarker(opening).opensItem();
    }

    private static boolean leadIn(List<List<StructureLine>> paragraphs, int at) {
        return paragraphs.get(at).getLast().worded().endsWith(LEAD_IN)
            && Optional.of(at + 1)
                .filter(next -> next < paragraphs.size())
                .map(paragraphs::get)
                .filter(NumberedParagraphs::numbered)
                .isPresent();
    }

    private static boolean introduction(List<List<StructureLine>> paragraphs, int at) {
        return at == 0
            && terminated(paragraphs.getFirst())
            && paragraphs.subList(1, paragraphs.size()).stream().allMatch(NumberedParagraphs::numbered);
    }

    /*
     * The ending is read from the wording rather than from the line, because a citation footnote is
     * written after the mark that ends the sentence and would otherwise hide it.
     */
    private static boolean terminated(List<StructureLine> paragraph) {
        String ending = paragraph.getLast().worded();
        return TERMINATION.stream().anyMatch(ending::endsWith);
    }

    private static Finding finding(SequencedCollection<StructureLine> paragraph, int counted) {
        return Finding.at(
            paragraph.getFirst().written(),
            ("Plain paragraph in a section body of %d paragraphs, where only one terminated opening "
                + "paragraph followed by numbered paragraphs may remain plain").formatted(counted)
        );
    }
}
