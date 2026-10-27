package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Geometry distinguishes reduced raised glyphs from baseline font-size changes and separate words.
 */
class PdfLineTest {

    private static final int WORD_BOTTOM = 15;

    private static final int WORD_RIGHT = 12;

    private static final PdfWord BASELINE = new PdfWord("21", new PdfWord.Box(0, 10, 10, 20));

    @ParameterizedTest
    @CsvSource({"10,14,19,212", "10,8,15,21^2^", "10,5,15,212", "15,8,15,21 ^2^"})
    void requiresBothReducedHeightAndRaisedBaseline(double left, double top, double bottom, String expected) {
        PdfWord digit = new PdfWord("2", new PdfWord.Box(left, top, left + 1, bottom));
        assertEquals(expected, new PdfLine(List.of(BASELINE, digit)).text());
    }

    @Test
    void keepsAnEmptyLineEmpty() {
        assertEquals("", new PdfLine(List.of()).text());
    }

    @Test
    void doesNotTreatUppercaseWordsAsInsertedUnitDesignations() {
        PdfWord word = new PdfWord("NOTE", new PdfWord.Box(10, 8, WORD_RIGHT, WORD_BOTTOM));
        assertEquals("21NOTE", new PdfLine(List.of(BASELINE, word)).text());
    }
}
