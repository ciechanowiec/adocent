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
 * Which side of a closing quotation mark the period takes when the quoted word ends past ASCII.
 *
 * <p>A Polish quotation ending in a word such as {@code było} or {@code wzór} carries sentence
 * punctuation and is reported like any other word, while an abbreviation and a capital initial keep
 * their period. A lowercase letter alone is no initial. English quotations whose words reach past
 * ASCII are read the same way as the plain ones.
 */
class QuotePunctuationTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Dostawca odpisał \"To było.\"", "Kreator mówi \"Wybierz wzór.\"", "Wynik brzmi \"są.\"",
            "Odpowiedź brzmi \"idę.\"", "Hasło brzmi \"być.\"", "Odpowiedź brzmi \"To jest.\"",
            "Pole podpisano \"Wybierz a.\"", "Komunikat brzmi \"Gotowe, wyślę.\""
        }
    )
    void objectsToAPolishPeriodInsideTheMarkAfterAWordPastAscii(String text) {
        assertEquals(1, this.inPolish(text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przepis zawiera skrót \"art.\"", "Podpisał się \"Jan K.\"", "Lista kończy się na \"itd.\"",
            "Tytuł brzmi \"inż.\"", "Podpisała się \"Anna Ł.\"", "Dostawca odpisał \"To było\".",
            "Kreator mówi \"Wybierz wzór\"."
        }
    )
    void acceptsAPolishAbbreviationInitialOrPeriodOutsideTheMark(String text) {
        assertEquals(List.of(), this.inPolish(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The vendor wrote \"it was\".", "The wizard says \"choose a café\".", "The answer was \"naïve\".",
            "The reply reads \"I go\".", "The field is labelled \"a\".", "The reply reads \"done, sent\","
        }
    )
    void objectsToAnEnglishPeriodOutsideTheMarkAfterAWordPastAscii(String text) {
        assertEquals(1, this.inEnglish(text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The vendor wrote \"it was.\"", "The wizard says \"choose a café.\"", "The answer was \"naïve.\"",
            "The note is signed \"John K.\"", "The list ends with \"etc.\"", "The field is labelled \"a.\"",
            "The reply reads \"done, sent,\" and stops."
        }
    )
    void acceptsAnEnglishPeriodInsideTheMark(String text) {
        assertEquals(List.of(), this.inEnglish(text), text);
    }

    private List<Finding> inEnglish(String body) {
        return new LanguageText(this.root, Language.ENGLISH).checked(new QuotePunctuation(), body);
    }

    private List<Finding> inPolish(String body) {
        return new LanguageText(this.root, Language.POLISH).checked(new QuotePunctuation(), body);
    }
}
