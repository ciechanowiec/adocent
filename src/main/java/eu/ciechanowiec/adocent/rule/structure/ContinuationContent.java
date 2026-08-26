package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Rejects a deeper list item detached from the continuation paragraph above it.
 *
 * <p>A continuation paragraph elaborates the item it is attached to, and a list nested under that
 * paragraph needs a second continuation marker to attach it to the same item. Without the second
 * marker Asciidoctor joins the deeper markers to the paragraph as literal text, so what the author
 * wrote as a nested list reaches the reader as dots in the middle of a sentence.
 */
record ContinuationContent() implements BuiltInCheck {

    private static final String CONTINUATION = "+";

    @Override
    public RuleId id() {
        return StructureReading.rule("ContinuationContent");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<StructureLine> lines = new StructureReading(document).lines();
        return IntStream.range(0, lines.size())
            .mapToObj(at -> finding(lines, at))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(List<StructureLine> lines, int at) {
        return Optional.of(lines.get(at))
            .filter(StructureLine::markup)
            .flatMap(line -> new ListMarker(line).rank())
            .flatMap(child -> detached(lines, at, child));
    }

    private static Optional<Finding> detached(List<StructureLine> lines, int at, int child) {
        return opener(lines, at)
            .flatMap(plus -> parent(lines, plus))
            .filter(parent -> child > parent)
            .map(_ -> raised(lines.get(at)));
    }

    /*
     * The item is properly attached when a continuation marker stands directly above it, so a
     * document that writes one is left alone before the paragraph above is walked at all.
     */
    private static Optional<Integer> opener(List<StructureLine> lines, int at) {
        return IntStream.iterate(at - 1, index -> index >= 0, index -> index - 1)
            .filter(index -> !lines.get(index).token().isEmpty())
            .boxed()
            .findFirst()
            .filter(index -> !CONTINUATION.equals(lines.get(index).token()))
            .flatMap(index -> marker(lines, index));
    }

    private static Optional<Integer> marker(List<StructureLine> lines, int from) {
        return IntStream.iterate(from, index -> index >= 0, index -> index - 1)
            .boxed()
            .filter(index -> decisive(lines.get(index)))
            .findFirst()
            .filter(index -> attached(lines.get(index)));
    }

    /*
     * The walk up the paragraph ends at the first line that settles where the paragraph begins:
     * a continuation marker, anything a list may open under, or a line the document quotes rather
     * than writes. Only the first of the three attaches the paragraph to an item.
     */
    private static boolean decisive(StructureLine line) {
        return !line.markup() || attached(line) || new ListBoundary(line).reached();
    }

    private static boolean attached(StructureLine line) {
        return line.markup() && CONTINUATION.equals(line.token());
    }

    private static Optional<Integer> parent(List<StructureLine> lines, int plus) {
        return new LinesAbove(lines).from(plus - 1).stream()
            .filter(above -> !above.token().isEmpty())
            .filter(above -> !CONTINUATION.equals(above.token()))
            .takeWhile(above -> above.heading().isEmpty())
            .map(above -> new ListMarker(above).rank())
            .flatMap(Optional::stream)
            .findFirst();
    }

    private static Finding raised(StructureLine line) {
        return Finding.at(
            line.written(),
            "Deeper list follows a continuation paragraph without the required `+` attachment, so "
                + "its marker renders as literal text"
        );
    }
}
