package eu.ciechanowiec.adocent.rule.source.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import eu.ciechanowiec.adocent.host.CodePointText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Superscript comparison keeps character identity while accepting the two written notations.
 */
class SuperscriptTextTest {

    private static final int UNMAPPED_CODE_POINT = 0x100010;

    @ParameterizedTest
    @CsvSource({"⁰¹²³⁴⁵⁶⁷⁸⁹,^0123456789^", "21¹,21^1^", "300⁹⁷,300^97^", "word¹,word^1^"})
    void comparesUnicodeDigitsLikeExplicitSuperscripts(String unicode, String marked) {
        assertEquals(SuperscriptText.comparable(marked), SuperscriptText.comparable(unicode));
        assertEquals(marked, SuperscriptText.marked(unicode));
    }

    @ParameterizedTest
    @CsvSource({"21^2^,212", "300^97^,30097", "1^a^,1a", "x^2^,x2"})
    void neverComparesRaisedCharactersLikeOrdinaryCharacters(String raised, String ordinary) {
        assertNotEquals(SuperscriptText.comparable(ordinary), SuperscriptText.comparable(raised));
    }

    @Test
    void joinsAdjacentRaisedRunsForComparison() {
        assertEquals(SuperscriptText.comparable("^97^"), SuperscriptText.comparable("^9^^7^"));
    }

    @Test
    void leavesIncompleteCaretNotationLiteral() {
        assertEquals("2^3 + 1", SuperscriptText.comparable("2^3 + 1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/^a/;\nb();\n/^c/;", "/^a/;\r\nb();\r\n/^c/;", "1^\n\n2^", "1^\n2\n3^"})
    void leavesCaretsMoreThanOneLineEndApartLiteral(String program) {
        assertEquals(program, SuperscriptText.comparable(program));
    }

    @Test
    void readsASuperscriptDividedByOneCarriageReturnAndLineFeed() {
        assertEquals(SuperscriptText.comparable("^1^\r\n^2^"), SuperscriptText.comparable("^1\r\n2^"));
    }

    @Test
    void doesNotReadAnOrdinaryDigitInsideASuperscript() {
        assertFalse(SuperscriptText.comparable("^9^").contains(SuperscriptText.comparable("9")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"A1", "1,2", "1+2", "1/2", "1.2"})
    void keepsDigitsRaisedBesideUppercaseLettersAndPunctuation(String text) {
        String raised = SuperscriptText.comparable("^" + text + "^");
        assertFalse(raised.contains(SuperscriptText.comparable("1")));
        assertNotEquals(SuperscriptText.comparable(text), raised);
    }

    @Test
    void keepsSupplementaryLowercaseLettersDistinctFromOrdinaryLetters() {
        assertFalse(SuperscriptText.comparable("^𝑥^").contains(SuperscriptText.comparable("𝑥")));
    }

    @Test
    void keepsPrivateUseTextDistinctFromTheSuperscriptComparisonAlphabet() {
        String ordinary = SuperscriptText.comparable("^1^") + Character.toString(UNMAPPED_CODE_POINT);
        assertFalse(SuperscriptText.comparable(ordinary).contains(SuperscriptText.comparable("^1^")));
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "\n", "\t", "[U+00A0]", "[U+202F]", "[U+2007]", "[U+2003]", "[U+2028]", "[U+2029]"})
    void retainsWhitespaceWithoutMakingRaisedDigitsOrdinary(@ConvertWith(CodePointText.class) String space) {
        String raised = SuperscriptText.comparable("^1" + space + "2^");
        assertEquals(SuperscriptText.comparable("^1^" + space + "^2^"), raised);
        assertFalse(raised.contains(SuperscriptText.comparable("1")));
        assertNotEquals(SuperscriptText.comparable("^12^"), raised);
    }

    @Test
    void acceptsUnicodeDigitsInsideExplicitSuperscriptMarkup() {
        assertEquals(SuperscriptText.comparable("^12^"), SuperscriptText.comparable("^1²^"));
        assertEquals(SuperscriptText.comparable("^12^"), SuperscriptText.comparable("^¹²^"));
    }
}
