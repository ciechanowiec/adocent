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
 * Requires a single direction on the supported uninterrupted arrow shafts.
 */
record ArrowDirection() implements BuiltInCheck {

    private static final String MESSAGE = "Arrow has two directions; use one head or draw separate arrows";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("ArrowDirection");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().map(ArrowGeometry::of)
            .flatMap(ArrowDirection::doubled).toList();
    }

    private static Stream<Finding> doubled(ArrowGeometry geometry) {
        return geometry.arrows().stream().filter(geometry::doubled).map(arrow -> found(geometry, arrow));
    }

    private static Finding found(ArrowGeometry geometry, DrawingArrow arrow) {
        DrawingPoint head = geometry.head(arrow);
        return geometry.block().line(head.row()).found(head.column(), MESSAGE);
    }
}
