package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What the box reading answers about the drawings the fixtures of the rule never draw.
 *
 * <p>The fixture of the rule draws one box with one wall missing, so three readings the rule rests
 * on go unasked there: two borders that share no corner at all, a line between two borders that
 * belongs to neither of them, and a wall that stands at the right edge of a box while the left edge
 * of it is gone.
 */
class BoxAlignmentTest {

    private static final String MISSING = "Box wall is missing at its border column 1";

    private static final String UNEQUAL = """
        = Title

        ....
        +-------+     +-------+
        | Cedar |---->| Birch |
        +-------+     | Grove |
                      +-------+
        ....
        """;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void checksEachBoxAgainstItsOwnBordersBesideATallerBox(boolean missing, @TempDir Path root) {
        String drawing = missing ? UNEQUAL.replace("| Cedar", "  Cedar") : UNEQUAL;
        assertEquals(
            missing ? List.of(MISSING) : List.of(),
            new DiagramWorkspace(root).drawn(drawing, new BoxAlignment())
        );
    }

    @Test
    void checksCornersOnABorderRowBesideATallerBox(@TempDir Path root) {
        assertEquals(
            List.of(1, 1),
            new DiagramWorkspace(root).columns(UNEQUAL.replace("| Cedar", "  Cedar"), new CornerSupport())
        );
    }

    @Test
    void findsNoWallOwedBetweenTwoBordersThatShareNoCorner(@TempDir Path root) {
        assertEquals(
            List.of(),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +--+
                    | a|
                    +--+

                         +--+
                         | b|
                         +--+
                    ....
                    """,
                new BoxAlignment()
            )
        );
    }

    @Test
    void readsALineWallingNeitherEdgeAsNoPartOfTheBox(@TempDir Path root) {
        assertEquals(
            List.of(),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +---+
                      ^
                    +---+
                    ....
                    """,
                new BoxAlignment()
            )
        );
    }

    @Test
    void readsALineWallingOnlyTheRightEdgeAsPartOfTheBox(@TempDir Path root) {
        assertEquals(
            List.of(MISSING),
            new DiagramWorkspace(root).drawn(
                """
                    = Title

                    .Diagram of the flow
                    ....
                    +---+
                        |
                    +---+
                    ....
                    """,
                new BoxAlignment()
            )
        );
    }
}
