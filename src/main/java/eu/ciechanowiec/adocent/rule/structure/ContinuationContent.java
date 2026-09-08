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
 *
 * <p>Whether it does is read from the parse rather than from the markup, because the renderer is
 * more forgiving than the shape suggests: a deeper list written after a blank line is attached to
 * the same parent and reaches the reader as the list it was written as, while the same list written
 * on the line directly below the paragraph is swallowed into it. Only the second is a finding.
 */
record ContinuationContent() implements BuiltInCheck {

    private static final String CONTINUATION = "+";

    @Override
    public RuleId id() {
        return StructureReading.rule("ContinuationContent");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<List<StructureLine>> readings = new StructureReading(document).readings();
        SwallowedMarkup swallowed = SwallowedMarkup.of(document, readings.getFirst());
        return readings.stream().flatMap(lines -> over(lines, swallowed).stream()).toList();
    }

    /*
     * One reading of one document, which is the document itself as readily as a cell of a table in
     * it. A deeper list is reported only where the parse shows the renderer swallowed its marker,
     * which is what tells a list the renderer refused from one it nested correctly.
     */
    private static List<Finding> over(List<StructureLine> lines, SwallowedMarkup swallowed) {
        return IntStream.range(0, lines.size())
            .mapToObj(at -> finding(lines, at, swallowed))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(
        List<StructureLine> lines, int at, SwallowedMarkup swallowed
    ) {
        return Optional.of(lines.get(at))
            .filter(StructureLine::markup)
            .filter(swallowed::swallowed)
            .flatMap(line -> new ListMarker(line).rank())
            .flatMap(child -> detached(lines, at, child));
    }

    private static Optional<Finding> detached(List<StructureLine> lines, int at, int child) {
        return attachment(lines, at)
            .flatMap(plus -> parent(lines, plus))
            .filter(parent -> child > parent)
            .map(_ -> raised(lines.get(at)));
    }

    /*
     * The continuation marker the paragraph above the swallowed line is attached with, if it is
     * attached at all. The walk up that paragraph ends at the first line that settles where the
     * paragraph begins: the marker itself, or anything a list may open under. Only the first of the
     * two attaches the paragraph to an item, and a paragraph attached to none swallowed the line for
     * a reason another rule of the group owns.
     */
    private static Optional<Integer> attachment(List<StructureLine> lines, int at) {
        return IntStream.iterate(at - 1, index -> index >= 0, index -> index - 1)
            .boxed()
            .filter(index -> decisive(lines.get(index)))
            .findFirst()
            .filter(index -> attached(lines.get(index)));
    }

    private static boolean decisive(StructureLine line) {
        return attached(line) || new ListBoundary(line).reached();
    }

    private static boolean attached(StructureLine line) {
        return CONTINUATION.equals(line.token());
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
