package eu.ciechanowiec.adocent.rule.source.search;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.text.Normalizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Characters a reader does not tell apart compare alike, and whitespace between characters of a script
 * written without spaces reads as nothing.
 *
 * <p>The characters a source file writes no escape for are built from their code points.
 */
class ComparedTextTest {

    private static final String SOFT_HYPHEN = Character.toString(0x00AD);

    private static final String NO_BREAK = Character.toString(0x00A0);

    private static final String NARROW_NO_BREAK = Character.toString(0x202F);

    private static final String IDEOGRAPHIC_SPACE = Character.toString(0x3000);

    private static final String SQUARED = Character.toString(0x00B2);

    @ParameterizedTest
    @ValueSource(ints = {0xFB00, 0xFB01, 0xFB02, 0xFB03, 0xFB04, 0xFB05, 0xFB06})
    void readsEveryLatinLigatureAsTheLettersItJoins(int ligature) {
        String letters = Normalizer.normalize(Character.toString(ligature), Normalizer.Form.NFKC);
        assertEquals("a " + letters + "x", ComparedText.folded("a " + Character.toString(ligature) + "x"));
    }

    @Test
    void readsASoftHyphenAsNothingInEnglishAndPolish() {
        assertEquals("regulation", ComparedText.folded("regu" + SOFT_HYPHEN + "lation"));
        assertEquals("przedstawia", ComparedText.folded("przed" + SOFT_HYPHEN + "stawia"));
    }

    @Test
    void readsEveryKindOfSpaceAsOneSpaceInEnglishAndPolish() {
        assertEquals("10 km away", ComparedText.collapsed("10" + NO_BREAK + "km" + NARROW_NO_BREAK + "away"));
        assertEquals(
            "w sprawie i z urzędu", ComparedText.collapsed("w" + NO_BREAK + "sprawie i" + NO_BREAK + "z \n urzędu")
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '=', textBlock = """
            汉字是|中国的文字。=汉字是中国的文字。
            ひらがなは|日本語の文字です。=ひらがなは日本語の文字です。
            「漢字」|と書く。=「漢字」と書く。
            """
    )
    void readsALineBreakBetweenChineseOrJapaneseCharactersAsNothing(String written, String read) {
        assertEquals(read, ComparedText.collapsed(written.replace('|', '\n')));
    }

    @Test
    void readsAnIdeographicSpaceBetweenJapaneseCharactersAsNothing() {
        assertEquals("日本語の文字", ComparedText.collapsed("日本語の" + IDEOGRAPHIC_SPACE + "文字"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '=', textBlock = """
            한글은|소리글자이다.=한글은 소리글자이다.
            汉字 is|written=汉字 is written
            The word|汉字=The word 汉字
            Komisja|przedstawia=Komisja przedstawia
            """
    )
    void keepsOneSpaceWhereEitherSideWritesSpaces(String written, String read) {
        assertEquals(read, ComparedText.collapsed(written.replace('|', '\n')));
    }

    @Test
    void readsWhitespaceAtEitherEndAsNothing() {
        assertEquals("The gate is open.", ComparedText.collapsed(" \n The gate is open. \n"));
        assertEquals("Brama jest otwarta.", ComparedText.collapsed(NO_BREAK + "Brama jest otwarta." + NO_BREAK));
    }

    @Test
    void leavesSuperscriptDigitsAndOrdinaryLettersAsTheyAre() {
        String raised = "art. 21" + SQUARED;
        assertEquals(raised, ComparedText.folded(raised));
        assertEquals("Zażółć gęślą jaźń", ComparedText.folded("Zażółć gęślą jaźń"));
    }
}
