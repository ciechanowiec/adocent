package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to a box corner that no wall meets.
 *
 * <p>This is the other half of the question the box alignment rule asks. That rule reads the walls
 * against the corners two borders share. This one reads a corner against the walls around it. A
 * corner is where a horizontal border meets a vertical wall, so a corner with nothing vertical
 * directly above it and nothing directly below it joins the border to nothing and is drawn where no
 * box turns.
 */
record CornerSupport() implements BuiltInCheck {

    private static final char CORNER = '+';

    private static final String VERTICAL = "|+^v";

    private static final String MESSAGE = "Box corner has no wall directly above or below it";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("CornerSupport");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(CornerSupport::unsupported).toList();
    }

    private static Stream<Finding> unsupported(DiagramBlock block) {
        return IntStream.range(0, block.height())
            .filter(row -> block.line(row).border())
            .boxed()
            .flatMap(row -> dangling(block, row));
    }

    private static Stream<Finding> dangling(DiagramBlock block, int row) {
        DiagramLine line = block.line(row);
        return line.columnsOf(CORNER).stream()
            .filter(column -> !supported(block, row, column))
            .map(column -> line.found(column, MESSAGE));
    }

    private static boolean supported(DiagramBlock block, int row, int column) {
        return block.is(row - 1, column, VERTICAL) || block.is(row + 1, column, VERTICAL);
    }
}
