package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the currency and optional ending conventions read an English document.
 *
 * <p>The rule objects to an amount that writes both the dollar sign and the name of the currency,
 * and leaves alone an amount with one currency mark, including a grouped amount followed by an
 * ordinary word, which is the English counterpart of a Polish rent written as {@code 4 200 zł}.
 *
 * <p>An ending in parentheses directly behind a word is objected to, the counterpart of a Polish
 * {@code kontenera(-ów)}, and a parenthesis holding a remark is left alone.
 *
 * <p>A unit written hard against its number is objected to, and a word that only begins like one is
 * left alone: the decade {@code 1970s}, the ordinal {@code 21st} and a word the writer ran into the
 * number. The Polish counterparts hold the same units and the Polish ways of naming a century.
 */
class EnglishConventionTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The fee is $40 dollars.", "The fee is $40 USD.", "The fee is $5 US dollars.",
            "The rent is $4,200 dollars.", "The grant is $1,250,000 USD.", "The rent is $4,200 US dollars."
        }
    )
    void objectsToASymbolAndANameInOneAmount(String text) {
        assertEquals(1, new LanguageText(this.root, Language.ENGLISH).checked(new Currency(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The fee is $40.", "The fee is 40 dollars.", "The rent is $4,200 monthly.", "The fee is 40 USD.",
            "The rent is $4,200.", "The rent is 4,200 dollars.", "The rent is $4,200, paid in dollars."
        }
    )
    void acceptsAnAmountWithOneCurrencyMark(String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new Currency(), text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Restart the container(s) now.", "List the user(s) who signed in.", "Copy the file(s) to the folder.",
            "Ask the reviewer(s) to approve it."
        }
    )
    void objectsToAnEndingInParentheses(String text) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new OptionalPlurals(), text);
        assertEquals(1, found.size(), text);
        String word = text.substring(0, text.indexOf(')') + 1);
        assertEquals(
            "'%s' writes the plural ending in parentheses".formatted(word.substring(word.lastIndexOf(' ') + 1)),
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Restart the containers now.", "Restart the container (see below) now.", "Restart the container (s) now.",
            "Restart the container(1) now."
        }
    )
    void acceptsAParenthesisThatHoldsNoEnding(String text) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new OptionalPlurals(), text), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The request times out after 5s.", "The archive is 512MB after compression.",
            "Polling runs every 250ms, then stops.", "The lease lasts 30min.", "The job retries after 12h.",
            "The token expires after 21s.", "The timeout is 3600s.", "Wait 10s before retrying.",
            "Keep the logs for 7d (one week)."
        }
    )
    void objectsToAUnitAgainstItsNumber(String text) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new Units(), text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ozone fell steadily since the late 1970s.", "Recovery is expected in the 21st century.",
            "The 2nd attempt succeeded.", "The 1st and 31st runs failed.", "Mills spread in the 1800s and 2000s.",
            "The request times out after 5{nbsp}s.", "The request times out after 21 s.", "Wait 5minutes first."
        }
    )
    void acceptsANumberWithoutAUnitAgainstIt(String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new Units(), text), text);
    }
}
