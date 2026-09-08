package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Rejects a list continuation marker with no list item open above it.
 *
 * <p>A continuation is a line holding a single plus sign, and it attaches the block below it to the
 * list item above it. With no item above it the plus sign has nothing to attach to and reaches the
 * reader as a literal plus sign in the body text. Asciidoctor reports nothing in that case, so the
 * defect is silent until a reader meets it.
 */
record OrphanContinuation() implements BuiltInCheck {

    private static final String CONTINUATION = "+";

    @Override
    public RuleId id() {
        return StructureReading.rule("OrphanContinuation");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<List<StructureLine>> readings = new StructureReading(document).readings();
        SwallowedMarkup swallowed = SwallowedMarkup.of(document, readings.getFirst());
        return readings.stream().flatMap(lines -> over(lines, swallowed).stream()).toList();
    }

    /*
     * One reading of one document, which is the document itself as readily as a cell of a table in
     * it. A marker is reported only where the parse shows the renderer read it as text, so a marker
     * that attached a block is left alone however far above it the item stands.
     */
    private static List<Finding> over(List<StructureLine> lines, SwallowedMarkup swallowed) {
        return IntStream.range(0, lines.size())
            .filter(at -> lines.get(at).markup())
            .filter(at -> CONTINUATION.equals(lines.get(at).token()))
            .filter(at -> !opened(lines, at))
            .filter(at -> swallowed.literal(lines.get(at)))
            .mapToObj(at -> finding(lines.get(at)))
            .toList();
    }

    /*
     * An item carries as many blocks as the author attaches to it, so the marker that attaches the
     * second block stands above content the first attachment already added rather than above the
     * item line itself. The walk therefore reads the whole run the marker sits in and stops only
     * where the run stops: at a blank line or a heading, neither of which any item reaches across.
     */
    private static boolean opened(List<StructureLine> lines, int at) {
        return new LinesAbove(lines).from(at - 1).stream()
            .takeWhile(previous -> !previous.token().isEmpty() && previous.heading().isEmpty())
            .anyMatch(previous -> new ListMarker(previous).opensList());
    }

    private static Finding finding(StructureLine line) {
        return Finding.at(
            line.written(),
            "List continuation `+` with no list item open above it, so it renders as a literal `+` "
                + "instead of attaching a block"
        );
    }
}
