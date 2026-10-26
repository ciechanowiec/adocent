package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class CarriedJsonTest {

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
