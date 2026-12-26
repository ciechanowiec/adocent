package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * A patch grows to every ink pixel it touches, including the ones on the edges of the map, and
 * marks each of them as seen.
 */
class InkPatchTest {

    private static final int COLUMNS = 3;

    private static final int ROWS = 3;

    private static final int CENTRE = 4;

    private static final TextBox WHOLE = new TextBox(0, 0, COLUMNS - 1, ROWS - 1);

    @Test
    void growsToEveryEdgeOfTheMapAndMarksEachPixelSeen() {
        boolean[] ink = new boolean[COLUMNS * ROWS];
        Arrays.fill(ink, true);
        boolean[] seen = new boolean[ink.length];
        assertEquals(WHOLE, InkPatch.grown(CENTRE, ink, seen, COLUMNS));
        boolean[] all = new boolean[ink.length];
        Arrays.fill(all, true);
        assertArrayEquals(all, seen);
    }
}
