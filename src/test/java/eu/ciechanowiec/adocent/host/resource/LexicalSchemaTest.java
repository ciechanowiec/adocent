package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LexicalSchemaTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"rule-wording", "citation-lexicons", "embedded-vocabulary", "built-in-rules", "language-parity",
            "review-rules"}
    )
    void validatesEveryNewlyGovernedCatalog(String name) {
        assertFalse(new CarriedJson(name).parsed().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "{}", "[]", "null", "{\"corpora\":{}}",
            "{\"corpora\":{},\"corpora\":{}}",
            "{\"corpora\":{\"sample\":{\"kind\":\"terms\",\"language\":\"de\",\"entries\":[\"word\"]}}}",
            "{\"corpora\":{\"sample\":{\"kind\":\"executable\",\"language\":\"en\",\"entries\":[\"word\"]}}}",
            "{\"corpora\":{\"sample\":{\"kind\":\"replacements\",\"language\":\"pl\",\"entries\":[\"a=b\"]}}}",
            "{\"corpora\":{\"sample\":{\"kind\":\"terms\",\"language\":\"en\",\"entries\":[\"\"]}}}"
        }
    )
    void refusesMalformedOrUndeclaredRuleData(String text) {
        assertThrows(FailedRunException.class, () -> new CarriedJson("rule-wording").parsed(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void refusesAStringInsteadOfACardinalBoolean(String language) {
        String text = """
            {"corpora":{"sample":{"kind":"counts","language":"%s",
            "entries":[{"word":"one","value":1,"kind":"UNIT","standalone":"true"}]}}}
            """.formatted(language);
        assertThrows(FailedRunException.class, () -> new CarriedJson("citation-lexicons").parsed(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void requiresEveryNamedVerbForm(String language) {
        String text = """
            {"corpora":{"sample":{"kind":"verbForms","language":"%s",
            "entries":{"base":{"pattern":"commence","replacement":"start"}}}}}
            """.formatted(language);
        assertThrows(FailedRunException.class, () -> new CarriedJson("rule-wording").parsed(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"fatal", "info", "ERROR"})
    void refusesAnUnknownBuiltInSeverity(String severity) {
        String text = new CarriedResource("/reference/built-in-rules.json").text()
            .replaceFirst("\"severity\": \"error\"", "\"severity\": \"" + severity + "\"");
        assertThrows(FailedRunException.class, () -> new CarriedJson("built-in-rules").parsed(text));
    }
}
