package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.drawing.DrawingBox;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.DiagramMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Rejects empty rectangular elements without choosing their label's wording or position.
 */
record ElementLabels() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return DiagramChecks.rule("ElementLabels");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(ElementLabels::empty).toList();
    }

    private static Stream<Finding> empty(DiagramBlock block) {
        List<String> rows = block.lines().stream().map(line -> line.written().text()).toList();
        return DrawingBox.of(rows).stream().filter(box -> !box.labelled(rows))
            .map(box -> block.line(box.top()).found(box.left(), block.said(DiagramMessage.UNLABELED_BOX)));
    }
}
