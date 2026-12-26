package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.DiagramMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Objects to a tab inside a diagram.
 *
 * <p>A diagram is drawn column by column, and a tab is drawn as however many columns the reader of
 * the moment happens to render it as, so every character after it stands somewhere else than where
 * it was drawn. The whole of the drawing after the tab is therefore misaligned for some readers and
 * aligned for others, which no amount of care in drawing it can fix.
 *
 * <p>A line is objected to once however many tabs it holds, because one line drawn with tabs is one
 * defect at one place, and the first tab is the place the alignment first gives way.
 */
record Tabs() implements BuiltInCheck {

    private static final char TAB = '\t';

    @Override
    public RuleId id() {
        return DiagramChecks.rule("Tabs");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream()
            .flatMap(
                block -> block.lines().stream().flatMap(
                    line -> line.columnsOf(TAB).stream().limit(1)
                        .map(column -> line.found(column, block.said(DiagramMessage.TAB)))
                )
            ).toList();
    }
}
