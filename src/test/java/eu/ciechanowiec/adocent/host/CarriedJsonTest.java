package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CarriedJsonTest {

    @Test
    void mapsEverySelectableGuidelineToOneBundledControlledFile() {
        List<JsonNode> guidelines = new CarriedJson("project-files").parsed().get("files").valueStream()
            .filter(entry -> entry.has("guidelineLanguage")).toList();
        Set<String> languages = JsonMapper.shared().readTree(
            new CarriedResource("/reference/adocent.schema.json").text()
        ).get("properties").get("guidelines").get("items").get("enum").valueStream()
            .map(JsonNode::asString).collect(Collectors.toSet());
        assertEquals(
            languages, guidelines.stream().map(entry -> entry.get("guidelineLanguage").asString())
                .collect(Collectors.toSet())
        );
        assertEquals(languages.size(), guidelines.size());
        assertTrue(guidelines.stream().allMatch(entry -> "controlled".equals(entry.get("policy").asString())));
        assertTrue(
            guidelines.stream().map(entry -> new CarriedResource("/initialization/" + entry.get("path").asString()))
                .allMatch(resource -> resource.textIfCarried().isPresent())
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "commands", "project-files", "source-records", "source-formats", "languagetool-policy",
            "polish-legal-notation"
        }
    )
    void readsTheBundledUsageCatalog(String name) {
        JsonNode catalog = new CarriedJson(name).parsed();
        assertTrue(catalog.isObject());
        assertFalse(catalog.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "null", "{}", "[]", "{\"categories\":[],\"categories\":[]}"})
    void refusesUnreadableOrIncompleteDistributionData(String text) {
        assertThrows(FailedRunException.class, () -> new CarriedJson("languagetool-policy").parsed(text));
    }

    @Test
    void preservesTheDocumentedFormatOrder() {
        assertEquals(
            List.of("html", "pdf", "docx"),
            new CarriedJson("commands").parsed().get("outputFormats").valueStream().map(JsonNode::asString).toList()
        );
    }

    @Test
    void refusesAnUndeclaredCatalog() {
        assertThrows(FailedRunException.class, () -> new CarriedJson("unknown").parsed("{}"));
    }
}
