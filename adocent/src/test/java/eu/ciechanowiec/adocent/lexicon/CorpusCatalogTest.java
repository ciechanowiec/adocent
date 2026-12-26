package eu.ciechanowiec.adocent.lexicon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CorpusCatalogTest {

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void refusesInvalidJavaExpressions(String language) {
        JsonNode sample = sample(language, "patterns", "[\"[\"]");
        assertThrows(FailedRunException.class, () -> CorpusCatalog.entries(sample));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void preservesRepeatedPatternsAndUnicodeWording(String language) {
        JsonNode sample = sample(language, "patterns", "[\"sąd\",\"sąd\"]");
        Map<String, JsonNode> entries = CorpusCatalog.entries(sample);
        assertEquals(sample.get("corpora").get("sample"), entries.get("sample"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void refusesTwoMeaningsForTheSameLexeme(String language) {
        JsonNode sample = sample(
            language, "identities", """
                [{"word":"all","identity":"scope:all"},{"word":"all","identity":"scope:each"}]
                """
        );
        FailedRunException failure = assertThrows(FailedRunException.class, () -> CorpusCatalog.entries(sample));
        assertTrue(Optional.ofNullable(failure.getMessage()).orElseThrow().contains("word"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void refusesRepeatedLightVerbGroupIdentities(String language) {
        JsonNode sample = sample(
            language, "lightVerbs", """
                [{"id":"have","verbs":["mieć"],"replacements":{"miejsce":"występować"}},
                 {"id":"have","verbs":["mieć"],"replacements":{"miejsce":"występować"}}]
                """
        );
        assertThrows(FailedRunException.class, () -> CorpusCatalog.entries(sample));
    }

    private static JsonNode sample(String language, String kind, String entries) {
        return JsonMapper.shared().readTree(
            "{\"corpora\":{\"sample\":{\"kind\":\"%s\",\"language\":\"%s\",\"entries\":%s}}}"
                .formatted(kind, language, entries)
        );
    }
}
