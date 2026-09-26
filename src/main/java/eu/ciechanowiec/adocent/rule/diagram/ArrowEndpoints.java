package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.DrawingArrow;
import eu.ciechanowiec.adocent.document.DrawingPoint;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Requires named endpoints on supported direct paths, leaving junction routing unassessed.
 */
record ArrowEndpoints() implements BuiltInCheck {

    private static final String MESSAGE = "Arrow does not connect two named elements; "
        + "attach both ends to labelled boxes or named lifelines";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("ArrowEndpoints");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().map(ArrowGeometry::of)
            .flatMap(ArrowEndpoints::missing).toList();
    }

    private static Stream<Finding> missing(ArrowGeometry geometry) {
        if (geometry.boxes().isEmpty() && geometry.lifelines().isEmpty()) {
            return Stream.empty();
        }
        return geometry.arrows().stream().filter(arrow -> !geometry.branched(arrow))
            .filter(arrow -> geometry.unnamed(arrow.before()) || geometry.unnamed(arrow.after()))
            .map(arrow -> found(geometry, arrow));
    }

    private static Finding found(ArrowGeometry geometry, DrawingArrow arrow) {
        DrawingPoint head = geometry.head(arrow);
        return geometry.block().line(head.row()).found(head.column(), MESSAGE);
    }
}
