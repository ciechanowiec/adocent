package eu.ciechanowiec.adocent.document.prose;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bounded finite clauses never certify arbitrary grammar.
 */
class ClauseShapeTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"participants receive materials,", "the clerk receives materials", "the clerk receives materials.",
            "The report is ready."}
    )
    void recognizesEnglishFiniteClauses(String text) {
        assertTrue(new ClauseShape(Language.ENGLISH).finite(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "uczestnicy otrzymują materiały,", "urząd wydaje decyzję", "Urząd jest gotowy.",
            "Usługa waliduje żądania.", "Usługa szyfruje odpowiedzi."
        }
    )
    void recognizesPolishFiniteClauses(String text) {
        assertTrue(new ClauseShape(Language.POLISH).finite(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ja waliduję żądania.", "Ty walidujesz żądania.", "Usługa WALIDUJE żądania.",
            "My walidujemy żądania.", "Wy walidujecie żądania.", "Usługi walidują żądania.",
            "Ja walidowałem żądania.", "Ja walidowałam żądania.", "Ty walidowałeś żądania.",
            "Ty walidowałaś żądania.", "Serwer walidował żądania.", "Usługa walidowała żądania.",
            "Narzędzie walidowało żądania.", "My walidowaliśmy żądania.", "My walidowałyśmy żądania.",
            "Wy walidowaliście żądania.", "Wy walidowałyście żądania.", "Klienci walidowali żądania.",
            "Usługi walidowały żądania."
        }
    )
    void recognizesSupplementedPolishFiniteForms(String text) {
        assertTrue(new ClauseShape(Language.POLISH).finite(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Usługa walidować żądania.", "Usługa walidująca żądania.", "Żądania walidowane przez usługę.",
            "Walidacja żądań.", "Waliduje żądania.", "Usługa quorinuje żądania.",
            "Usługa walidujex żądania.", "Usługa zwaliduje żądania.", "Usługa walidowałaby żądania.",
            "Usługa która waliduje żądania.", "Usługa i klient walidują żądania."
        }
    )
    void preservesUnsupportedPolishClauseForms(String text) {
        assertFalse(new ClauseShape(Language.POLISH).finite(text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"walidacja żądań", "walidacja danych"})
    void retainsPolishNominalFragments(String text) {
        assertTrue(new ClauseShape(Language.POLISH).nominal(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"the materials participants receive,", "materials received by participants,",
            "the receiving office,", "materials that participants receive,", "New York,", "API identifiers,",
            "`itemCount`,", "training materials,", "the service waliduje requests"}
    )
    void preservesFragments(String text) {
        assertFalse(new ClauseShape(Language.ENGLISH).finite(text), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The worker matches parcels.", "ENGLISH|The service records responses",
            "ENGLISH|The clerk receives materials.", "POLISH|Pilot lata nad rampą.",
            "POLISH|Serwer sprawdza żądania."
        }
    )
    void admitsAmbiguousPredicatesOnlyAsPossiblyFinite(Language language, String text) {
        ClauseShape shape = new ClauseShape(language);
        assertTrue(shape.possiblyFinite(text), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The worker matches parcels.", "ENGLISH|The service records responses",
            "POLISH|Pilot lata nad rampą."
        }
    )
    void keepsAmbiguousPredicatesOutOfDefiniteClauses(Language language, String text) {
        assertFalse(new ClauseShape(language).finite(text), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|training materials", "ENGLISH|the matching parcels", "ENGLISH|`itemCount`,",
            "POLISH|walidacja żądań", "POLISH|lata nad rampą", "POLISH|Dron lata nad rampą."
        }
    )
    void preservesFragmentsAsImpossibleClauses(Language language, String text) {
        assertFalse(new ClauseShape(language).possiblyFinite(text), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {"ENGLISH|Only Noël. The report is ready.", "POLISH|Tylko kłam. Raport jest gotowy."}
    )
    void readsOnlyTheFirstSentenceWhenItEndsAfterAnAccentedLetter(Language language, String text) {
        assertFalse(new ClauseShape(language).finite(text), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|the clerk receives Noël. the report is ready", "POLISH|Urząd opisał przykład. Raport jest gotowy.",
            "POLISH|Usługa waliduje przykład. Raport jest gotowy."
        }
    )
    void recognizesAFiniteFirstSentenceThatEndsAfterAnAccentedLetter(Language language, String text) {
        assertTrue(new ClauseShape(language).finite(text), text);
    }
}
