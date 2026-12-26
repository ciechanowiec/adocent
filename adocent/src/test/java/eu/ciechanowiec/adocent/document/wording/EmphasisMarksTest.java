package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The marks of emphasis that the checks of words and phrases read as spaces.
 *
 * <p>Each mark that renders as emphasis is blanked in place, so a word keeps its column, and every
 * character that a reader is shown as written stays.
 */
class EmphasisMarksTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Remember! A fine.|'Remember! A fine.'",
            "_Remember!_ A fine.|' Remember!  A fine.'",
            "__Remember!__ A fine.|'  Remember!   A fine.'",
            "*Remember!* A fine.|' Remember!  A fine.'",
            "**Remember!** A fine.|'  Remember!   A fine.'",
            "#Remember!# A fine.|' Remember!  A fine.'",
            "##Remember!## A fine.|'  Remember!   A fine.'",
            "Sieć *WiFi* działa.|'Sieć  WiFi  działa.'",
            "Pole _okres czasu_ jest puste.|'Pole  okres czasu  jest puste.'",
            "Przy [.underline]#wejściu# stoi biuro.|'Przy              wejściu  stoi biuro.'"
        }
    )
    void blanksEveryMarkOfEmphasisInPlace(String written, String read) {
        assertEquals(read, FormattingMarks.unemphasized(written));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The rate is 5 * 2 points.",
            "The total is 2*3*4 points.",
            "Escape it as \\*Remember!* in the source.",
            "Tag the issue #42 and close #43 later.",
            "The field MAX_SIZE_LIMIT holds the cap.",
            "Wynik to 5 * 2 punkty.",
            "Oznacz zgłoszenie #42 i zamknij #43 później.",
            "Pole MAKS_ROZMIAR_LIMIT trzyma limit."
        }
    )
    void keepsEveryMarkThatIsNoEmphasis(String written) {
        assertEquals(written, FormattingMarks.unemphasized(written));
    }
}
