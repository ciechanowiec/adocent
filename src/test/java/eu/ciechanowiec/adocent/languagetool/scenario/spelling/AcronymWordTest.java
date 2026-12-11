package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An acronym left to the acronym check rather than reported as a misspelling or an abbreviation.
 */
class AcronymWordTest {

    private static final RuleId ENGLISH_SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final RuleId POLISH_SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_PL_PL");

    private static final RuleId LETTER_CASE = RuleId.of(
        "LanguageTool", "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER"
    );

    private static final RuleId ABBREVIATION = RuleId.of("LanguageTool", "SKROTY_Z_KROPKA");

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The NIMH funds the new study.",
            "Doctors offer rTMS when other treatments fail.",
            "Staff keep both AEDs near the main exit.",
            "The GALEX telescope observed the sky.",
            "Both ZQRTEXs start first.",
            "The ZQ module starts first.",
            "The ZQRTEX module starts first."
        }
    )
    void raisesNoSpellingFindingForAnAcronymInEnglishText(String body) {
        assertEquals(List.of(), this.flagged(Language.ENGLISH, ENGLISH_SPELLING, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Instytut IBE publikuje nowe dane.",
            "Proces kończy błąd OOM w kontenerze.",
            "Plik opisuje mechanizm IPC w systemie.",
            "Defibrylator AED wisi przy wejściu.",
            "Moduł ZQ startuje jako pierwszy.",
            "Moduł ZQRTEX startuje jako pierwszy."
        }
    )
    void raisesNoSpellingFindingForAnAcronymInPolishText(String body) {
        assertEquals(List.of(), this.flagged(Language.POLISH, POLISH_SPELLING, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The hOUSE stands on the hill.|hOUSE",
            "All HOUSEs stand on the hill.|HOUSEs",
            "The ZQRTEXY module starts first.|ZQRTEXY",
            "Doctors offer rtTMS when other treatments fail.|rtTMS",
            "The tenant will recieve the lease by mail.|recieve"
        }
    )
    void keepsTheSpellingFindingOutsideTheAcronymFormInEnglishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.ENGLISH, ENGLISH_SPELLING, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Na drzwiach wisi napis UWAGAAA dla gości.|UWAGAAA",
            "Moduł ZQRTEXY startuje jako pierwszy.|ZQRTEXY",
            "Kontroler zarzadza zadaniami w klastrze.|zarzadza"
        }
    )
    void keepsTheSpellingFindingOutsideTheAcronymFormInPolishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.POLISH, POLISH_SPELLING, body));
    }

    /*
     * The Polish spelling rule leaves a word mixing small letters and capitals to the rule about
     * letter case, so a word typed in the wrong case stays reported there.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "To jest wAŻNE ogłoszenie.|wAŻNE",
            "Każda kLASA ma swoją salę.|kLASA",
            "Lekarz zaleca rtTMS, gdy inne terapie zawodzą.|rtTMS"
        }
    )
    void keepsTheCaseFindingForAWordTypedInTheWrongCaseInPolishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.POLISH, LETTER_CASE, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Szczepienia odbywają się w POZ lub w szkole.",
            "Zapytaj lekarza POZ o termin.",
            "Placówki POZ, szpitale i apteki działają.",
            "Zobacz poz. 3 w tabeli."
        }
    )
    void raisesNoAbbreviationFindingForAnAcronymInPolishText(String body) {
        assertEquals(List.of(), this.flagged(Language.POLISH, ABBREVIATION, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Zobacz poz 3 w tabeli.|poz",
            "Poz 3 w tabeli jest pusta.|Poz",
            "Koszt etapu IV w planie, np jutro.|np"
        }
    )
    void keepsTheAbbreviationFindingForAWordNotInCapitalsInPolishText(String body, String word) {
        assertEquals(List.of(word), this.flagged(Language.POLISH, ABBREVIATION, body));
    }

    private List<String> flagged(Language language, RuleId rule, String body) {
        return new SpellingFindings(this.root, language).raised(body, rule.name()).stream().map(SpelledWord::word)
            .toList();
    }
}
