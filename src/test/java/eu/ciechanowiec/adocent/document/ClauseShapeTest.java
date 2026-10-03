package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import org.junit.jupiter.params.ParameterizedTest;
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
}
