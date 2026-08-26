package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Objects to a lifeline of a sequence diagram that leaves the column its participant keeps.
 *
 * <p>A sequence diagram draws each participant as a vertical line running the height of the drawing,
 * and the whole of what such a diagram says depends on those lines staying in one column each: a
 * lifeline that drifts by a column makes the message drawn across it appear to reach a participant
 * it does not reach. The columns most of the rows agree on are taken to be the lifelines, and a
 * vertical stroke drawn anywhere else is a lifeline that wandered.
 *
 * <p>The rule reads only a drawing that could be a sequence diagram. A drawing that draws a plus
 * sign is a box drawing, whose vertical strokes are box walls the alignment rules already read, and
 * a drawing of too few rows or of fewer than two lifelines has nothing for a lifeline to be out of
 * line with.
 */
record LifelineAlignment() implements BuiltInCheck {

    private static final char LIFELINE = '|';

    private static final char CORNER = '+';

    /*
     * Below this many rows a drawing is too short for the columns of it to say what the lifelines
     * of the drawing are, and a stroke drawn out of line is as likely to be the drawing itself.
     */
    private static final int ROWS = 5;

    private static final int LIFELINES = 2;

    private static final int HALF = 2;

    private static final String MESSAGE
        = "Lifeline is not aligned with the fixed column its participant keeps";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("LifelineAlignment");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new Diagrams(document).all().stream().flatMap(LifelineAlignment::strayed).toList();
    }

    private static Stream<Finding> strayed(DiagramBlock block) {
        List<DiagramLine> rows = block.lines().stream().filter(LifelineAlignment::vertical).toList();
        if (boxed(block) || rows.size() < ROWS) {
            return Stream.empty();
        }
        Set<Integer> kept = kept(rows);
        return kept.size() < LIFELINES
            ? Stream.empty()
            : rows.stream().flatMap(line -> stray(line, kept));
    }

    private static boolean boxed(DiagramBlock block) {
        return block.lines().stream().anyMatch(line -> !line.columnsOf(CORNER).isEmpty());
    }

    private static boolean vertical(DiagramLine line) {
        return !line.columnsOf(LIFELINE).isEmpty();
    }

    /*
     * A column at least half of the rows draw a stroke in is a lifeline of the drawing, which is
     * what lets the columns the participants keep be found without the diagram naming them.
     */
    private static Set<Integer> kept(Collection<DiagramLine> rows) {
        Map<Integer, Long> drawn = rows.stream()
            .flatMap(line -> line.columnsOf(LIFELINE).stream())
            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return drawn.entrySet().stream()
            .filter(column -> column.getValue() * HALF >= rows.size())
            .map(Map.Entry::getKey)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Stream<Finding> stray(DiagramLine line, Collection<Integer> kept) {
        return line.columnsOf(LIFELINE).stream()
            .filter(column -> !kept.contains(column))
            .map(column -> line.found(column, MESSAGE));
    }
}
