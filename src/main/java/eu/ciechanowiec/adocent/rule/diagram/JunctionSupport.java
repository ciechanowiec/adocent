package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to a junction of connectors that only one segment reaches.
 *
 * <p>A plus sign in a drawing marks a place where lines meet, so it owes at least two segments: two
 * make a corner or a straight run through, three make a tee, four make a crossing. One segment makes
 * none of those. It is a connector that was drawn towards a branch and then stopped one column or
 * one row short of it, and the reader sees a line that ends in a mark meaning it does not.
 *
 * <p>Unlike the corner rule, this one reads every line of the drawing rather than the borders alone,
 * because a junction is drawn wherever two connectors meet and not only along the edge of a box.
 */
record JunctionSupport() implements BuiltInCheck {

    private static final char JUNCTION = '+';

    private static final String HORIZONTAL = "-<>";

    private static final String VERTICAL = "|+^v";

    private static final long ALONE = 1;

    private static final String MESSAGE = "Connector junction has only one attached segment; "
        + "align it with its vertical branch or remove the dangling plus sign";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("JunctionSupport");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(JunctionSupport::lonely).toList();
    }

    private static Stream<Finding> lonely(DiagramBlock block) {
        return IntStream.range(0, block.height()).boxed().flatMap(row -> dangling(block, row));
    }

    private static Stream<Finding> dangling(DiagramBlock block, int row) {
        DiagramLine line = block.line(row);
        return line.columnsOf(JUNCTION).stream()
            .filter(column -> attached(block, row, column) == ALONE)
            .map(column -> line.found(column, MESSAGE));
    }

    private static long attached(DiagramBlock block, int row, int column) {
        return Stream.of(
            block.is(row, column - 1, HORIZONTAL),
            block.is(row, column + 1, HORIZONTAL),
            block.is(row - 1, column, VERTICAL),
            block.is(row + 1, column, VERTICAL)
        ).filter(Boolean::booleanValue).count();
    }
}
