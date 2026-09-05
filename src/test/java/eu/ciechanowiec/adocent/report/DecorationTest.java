package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/*
 * Color and symbol are one decision. A stream that was redirected somewhere carries the words alone,
 * so a reader of the file it went to has nothing to strip.
 */
class DecorationTest {

    private static final String ESCAPE = "\033[";

    private static final String WORD = "error";

    private static final Decoration PLAIN = new Decoration(false);

    private static final Decoration DECORATED = new Decoration(true);

    @Test
    void writesTheWordAndNothingElseWhereTheStreamTakesNoColor() {
        assertEquals(WORD, PLAIN.red(WORD));
        assertEquals(WORD, PLAIN.yellow(WORD));
        assertEquals(WORD, PLAIN.green(WORD));
        assertEquals(WORD, PLAIN.cyan(WORD));
        assertEquals(WORD, PLAIN.bold(WORD));
        assertEquals(WORD, PLAIN.faint(WORD));
    }

    @Test
    void wrapsTheWordWhereTheStreamTakesColorAndStillCarriesIt() {
        assertTrue(DECORATED.red(WORD).startsWith(ESCAPE), DECORATED.red(WORD));
        assertTrue(DECORATED.red(WORD).contains(WORD));
        assertTrue(DECORATED.red(WORD).endsWith("\033[0m"), DECORATED.red(WORD));
    }

    @Test
    void tellsOneColorFromAnother() {
        assertNotEquals(DECORATED.red(WORD), DECORATED.yellow(WORD));
        assertNotEquals(DECORATED.bold(WORD), DECORATED.faint(WORD));
        assertNotEquals(DECORATED.green(WORD), DECORATED.cyan(WORD));
    }

    @Test
    void writesNoMarkAtAllWhereTheStreamTakesNoSymbol() {
        assertEquals("", PLAIN.succeeded());
        assertEquals("", PLAIN.failed());
        assertEquals("", PLAIN.warned());
    }

    /*
     * A mark carries the space that separates it from what it marks, so a stream taking no symbol
     * leaves no space where the symbol would have been and the line starts at its first word.
     */
    @Test
    void carriesTheSpaceThatSeparatesAMarkFromWhatItMarks() {
        assertTrue(DECORATED.succeeded().endsWith(" "), DECORATED.succeeded());
        assertEquals(2, DECORATED.failed().length(), DECORATED.failed());
        assertNotEquals(DECORATED.warned(), DECORATED.failed());
    }
}
