package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The drawings the lifeline reading stands down over, none of which its fixture can draw.
 *
 * <p>The fixture of the rule draws a sequence diagram whose lifeline wandered, so the three
 * drawings the rule refuses to read are drawn here instead: a box drawing, a drawing of too few
 * rows to say what its lifelines are, and a drawing with only one stable lifeline column.
 */
class LifelineAlignmentTest {

    @Test
    void readsNoLifelineInADrawingMadeOfBoxes(@TempDir Path root) {
        assertEquals(
            List.of(),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +---+
                    | | |
                    |   |
                    |   |
                    |   |
                    +---+
                    ....
                    """,
                new LifelineAlignment()
            )
        );
    }

    @Test
    void readsNoLifelineInADrawingOfTooFewRows(@TempDir Path root) {
        assertEquals(
            List.of(),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    ....
                    alpha  beta
                    |      |
                    |----->|
                    |      |
                    ....
                    """,
                new LifelineAlignment()
            )
        );
    }

    @Test
    void declinesToChooseASecondLifelineWithoutAStableColumn(@TempDir Path root) {
        assertEquals(
            List.of(),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    ....
                    alpha    beta
                    |------>|
                    |------->|
                    |        |
                    |         |
                    |          |
                    ....
                    """,
                new LifelineAlignment()
            )
        );
    }
}
