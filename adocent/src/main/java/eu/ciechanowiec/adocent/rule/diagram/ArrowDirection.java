package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.drawing.DrawingArrow;
import eu.ciechanowiec.adocent.document.drawing.DrawingPoint;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.DiagramMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Requires a single direction on the supported uninterrupted arrow shafts.
 */
record ArrowDirection() implements BuiltInCheck {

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
        return geometry.block().line(head.row())
            .found(head.column(), geometry.block().said(DiagramMessage.TWO_DIRECTIONS));
    }
}
