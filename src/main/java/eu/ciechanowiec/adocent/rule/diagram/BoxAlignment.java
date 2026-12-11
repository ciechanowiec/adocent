package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.drawing.DrawingBox;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.DiagramMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to a box whose walls do not stand under the corners of its own borders.
 *
 * <p>A box is bounded above and below by a border line, and the corners the two borders share are
 * the columns the walls of the box have to be drawn in. A line between the borders that draws a wall
 * at the outer edge of the box is a line inside that box, so every shared column of it owes a wall,
 * and a column that draws something else has a wall the reader can see broken. A line that draws no
 * wall at either edge is not part of the box at all and is left alone, which is what lets a caption
 * or a stretch of prose stand between two unrelated boxes without being read as one of them.
 */
record BoxAlignment() implements BuiltInCheck {

    private static final char CORNER = '+';

    private static final String WALLS = "|+";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("BoxAlignment");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(BoxAlignment::boxed).toList();
    }

    private static Stream<Finding> boxed(DiagramBlock block) {
        List<String> lines = block.lines().stream().map(line -> line.written().text()).toList();
        return DrawingBox.of(lines).stream().flatMap(box -> walled(block, box));
    }

    private static Stream<Finding> walled(DiagramBlock block, DrawingBox box) {
        List<Integer> shared = shared(block.line(box.top()), block.line(box.bottom())).stream()
            .filter(column -> column >= box.left() && column <= box.right()).toList();
        return shared.isEmpty() ? Stream.empty()
            : IntStream.range(box.top() + 1, box.bottom())
                .mapToObj(block::line)
                .filter(line -> inside(line, shared))
                .flatMap(line -> missing(block, line, shared));
    }

    /*
     * The outer edges of the box are the leftmost and the rightmost of the columns its two borders
     * share, and a line that draws a wall at either of them is a line the box runs through.
     */
    private static boolean inside(DiagramLine line, List<Integer> shared) {
        return line.is(shared.getFirst(), WALLS) || line.is(shared.getLast(), WALLS);
    }

    private static Stream<Finding> missing(DiagramBlock block, DiagramLine line, Collection<Integer> shared) {
        return shared.stream()
            .filter(column -> !line.is(column, WALLS))
            .map(column -> line.found(column, block.said(DiagramMessage.MISSING_WALL, column + 1)));
    }

    private static List<Integer> shared(DiagramLine top, DiagramLine bottom) {
        Set<Integer> below = Set.copyOf(bottom.columnsOf(CORNER));
        return top.columnsOf(CORNER).stream().filter(below::contains).toList();
    }
}
