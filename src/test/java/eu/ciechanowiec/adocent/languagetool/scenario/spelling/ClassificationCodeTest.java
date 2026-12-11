package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A classification code of one capital letter and digits read as a code rather than a misspelling.
 */
class ClassificationCodeTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|The code B05 marks measles.",
            "ENGLISH|The code B05.0 marks measles with encephalitis.",
            "ENGLISH|The complication has the code G05.1* in the table.",
            "ENGLISH|Send the form W01 to the office.",
            "ENGLISH|Category D1 covers small buses.",
            "POLISH|Kod B05 oznacza odrę.",
            "POLISH|Kod B05.0 oznacza odrę z zapaleniem mózgu.",
            "POLISH|Powikłanie ma w tabeli kod G05.1*.",
            "POLISH|Wyślij formularz W01 do urzędu.",
            "POLISH|Kategoria D1 obejmuje małe autobusy."
        }
    )
    void raisesNothingForACode(Language language, String body) {
        assertEquals(List.of(), this.flagged(language, body));
    }

    /*
     * The English spelling rule passes over every word holding a digit, so only the Polish rule has a
     * finding to keep here. The English rows above show that both languages read a code alike.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|Tabela stosuje ICD10 w tym miejscu.|ICD10",
            "POLISH|Przychodnia podaje Gardasil9 nastolatkom.|Gardasil9",
            "POLISH|Kod B0512 ma za dużo cyfr.|B0512"
        }
    )
    void keepsTheFindingForAWordThatIsNoCode(Language language, String body, String word) {
        assertEquals(List.of(word), this.flagged(language, body));
    }

    private List<String> flagged(Language language, String body) {
        return new SpellingFindings(this.root, language).raised(body).stream().map(SpelledWord::word).toList();
    }
}
