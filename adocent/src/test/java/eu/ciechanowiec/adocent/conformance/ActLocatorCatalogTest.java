package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The checked act formats, unit identities and wording remain one closed contract.
 */
class ActLocatorCatalogTest {

    private static final String ACT_LOCATORS = "actLocators";

    @Test
    void declaresExactlyTheImplementedActFormatsAndSourceTypes() {
        JsonNode formats = new CatalogSample("source-formats").parsed();
        assertEquals(
            List.of("portable-document", "word", "markup"), formats.get("formats").valueStream()
                .filter(format -> !format.get(ACT_LOCATORS).isEmpty()).map(format -> format.get("id").asString())
                .toList()
        );
        List<String> declared = formats.get(ACT_LOCATORS).get("sourceTypes").valueStream().map(JsonNode::asString)
            .toList();
        assertEquals(List.of("source.type.polishAct", "source.type.euAct"), declared);
        Set<String> types = Arrays.stream(SourceType.values()).map(SourceType::id).collect(Collectors.toSet());
        assertTrue(types.containsAll(declared));
    }

    @Test
    void givesEveryStatutoryUnitAStableKeywordInBothLanguages() {
        JsonNode keywords = new CatalogSample("source-formats").parsed().get(ACT_LOCATORS).get("keywords");
        assertEquals(
            PolishLegalNotation.units().stream().map(LegalUnit::keyword).collect(Collectors.toSet()),
            Set.copyOf(keywords.propertyNames())
        );
        for (String keyword : keywords.propertyNames()) {
            LocatorWord identity = Arrays.stream(LocatorWord.values())
                .filter(word -> word.id().equals(keywords.get(keyword).asString())).findFirst().orElseThrow();
            assertKeywordLanguages(keyword, identity);
        }
    }

    private static void assertKeywordLanguages(String keyword, LocatorWord identity) {
        for (Language language : Language.values()) {
            assertEquals(keyword, WordingCatalog.carried().text(identity, language));
        }
    }

    @Test
    void declaresParagraphLocatorsForEverySupportedActArchive() {
        JsonNode catalog = new CatalogSample("source-formats").parsed();
        List<JsonNode> supported = catalog.get("formats").valueStream()
            .filter(format -> !format.get(ACT_LOCATORS).isEmpty()).toList();
        for (JsonNode format : supported) {
            List<String> forms = format.get(ACT_LOCATORS).valueStream().map(JsonNode::asString).toList();
            assertTrue(forms.containsAll(List.of("§ N", "§ N ust. N pkt N", "§ N-N", "§ N i N")));
        }
        assertTrue(catalog.get(ACT_LOCATORS).get("outerUnit").asString().contains("explicit statutory heading"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sourceTypes", "keywords", "grammar", "headings", "limitations", "outerUnit"})
    void refusesAnIncompleteActLocatorContract(String property) {
        ObjectNode catalog = (ObjectNode) new CatalogSample("source-formats").parsed();
        ((ObjectNode) catalog.get(ACT_LOCATORS)).remove(property);
        assertThrows(FailedRunException.class, () -> new CatalogSample("source-formats").validate(catalog.toString()));
    }
}
