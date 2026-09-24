package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Explicit participant associations preserve short sequences and replace statistical column guesses.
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
    void acceptsAlignedLifelinesInAShortSequence(@TempDir Path root) {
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
    void usesTheFirstCompleteNameAssociationInsteadOfAMajority(@TempDir Path root) {
        assertEquals(
            List.of(
                "Lifeline is not aligned with the fixed column its participant keeps",
                "Lifeline is not aligned with the fixed column its participant keeps",
                "Lifeline is not aligned with the fixed column its participant keeps"
            ),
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
