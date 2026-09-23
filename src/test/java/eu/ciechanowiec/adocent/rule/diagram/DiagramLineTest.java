package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What one line of a drawing reads as where it draws nothing at all.
 *
 * <p>A row of a drawing that carries whitespace and nothing else draws in no column, so the reading
 * that finds the last column a line draws in has to answer for a line that has none. The trailing
 * whitespace rule is the one that asks it, so it is the rule the reading is checked through, and a
 * row that does draw is read through it as well, to show that the reading answers the two alike.
 */
class DiagramLineTest {

    private static final String TRAILING
        = "The line of the diagram ends in whitespace that draws nothing; remove it";

    @Test
    void readsARowDrawingNothingAsEndingBeforeItsFirstColumn(@TempDir Path root) {
        assertEquals(
            List.of(1),
            new DiagramWorkspace(root).columns(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +---+
                    \s\s\s
                    +---+
                    ....
                    """,
                new TrailingSpace()
            )
        );
    }

    @Test
    void readsARowDrawingNothingAsOneObjectedTo(@TempDir Path root) {
        assertEquals(
            List.of(TRAILING),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +---+
                    \s\s\s
                    +---+
                    ....
                    """,
                new TrailingSpace()
            )
        );
    }

    @Test
    void readsARowDrawingSomethingAsEndingAfterItsLastColumn(@TempDir Path root) {
        assertEquals(
            List.of(6),
            new DiagramWorkspace(root).columns(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +---+
                    |   |\s\s
                    +---+
                    ....
                    """,
                new TrailingSpace()
            )
        );
    }
}
