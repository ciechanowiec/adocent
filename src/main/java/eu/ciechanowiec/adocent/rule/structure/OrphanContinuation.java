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
        List<StructureLine> lines = new StructureReading(document).lines();
        return IntStream.range(0, lines.size())
            .filter(at -> lines.get(at).markup())
            .filter(at -> CONTINUATION.equals(lines.get(at).token()))
            .filter(at -> !opened(lines, at))
            .mapToObj(at -> finding(lines.get(at)))
            .toList();
    }

    private static boolean opened(List<StructureLine> lines, int at) {
        return new LinesAbove(lines).from(at - 1).stream()
            .filter(previous -> !previous.token().isEmpty())
            .filter(previous -> !CONTINUATION.equals(previous.token()))
            .findFirst()
            .filter(previous -> previous.heading().isEmpty())
            .filter(previous -> new ListMarker(previous).opensList())
            .isPresent();
    }

    private static Finding finding(StructureLine line) {
        return Finding.at(
            line.written(),
            "List continuation `+` with no list item open above it, so it renders as a literal `+` "
                + "instead of attaching a block"
        );
    }
}
