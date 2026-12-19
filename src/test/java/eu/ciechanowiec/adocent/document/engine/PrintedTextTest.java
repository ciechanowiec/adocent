package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/*
 * The characters a line of prose prints and the lines it wraps to: the target of a link, a cross
 * reference or an anchor and the marks of inline formatting are written but never printed.
 */
class PrintedTextTest {

    private static final double PRECISION = 1.0e-9;

    @Test
    void countsOnlyTheCharactersProsePrints() {
        assertEquals(
            PrintedText.length("See the rules and the code of the release notes for more."),
            PrintedText.length(
                "See xref:#rules-of-a-document[the rules] and the `code` of the "
                    + "https://example.com/a/very/long/address[release notes] for *more*.[[anchor]]"
            )
        );
        assertEquals(PrintedText.length("See Rules."), PrintedText.length("See <<rules,Rules>>."));
        assertEquals("a snake_case name".length(), PrintedText.length("a snake_case name"));
    }

    @Test
    void wrapsTextIntoWholeLinesOfAtLeastOne() {
        assertEquals(1, PrintedText.lines(0, 10), PRECISION);
        assertEquals(1, PrintedText.lines(10, 10), PRECISION);
        assertEquals(2, PrintedText.lines(11, 10), PRECISION);
        assertTrue(PrintedText.perLine(100) < PrintedText.perLine(200));
        assertTrue(PrintedText.perLine(0) > 0);
    }
}
