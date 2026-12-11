package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every language-specific built-in rule has a reviewed counterpart or an explicit limitation.
 */
class LanguageParityContractTest {

    private static final String CATEGORY = "LanguageTool.category.";

    @Test
    void accountsForEveryLanguageSpecificRuleExactlyOnce() {
        Set<String> expected = new RuleCatalog().rules().stream().filter(rule -> !"any".equals(rule.languages()))
            .map(rule -> rule.id().toString()).collect(Collectors.toUnmodifiableSet());
        List<String> written = entries().stream().map(entry -> entry.required("rule").asString()).toList();
        assertEquals(expected, Set.copyOf(written));
        assertEquals(written.size(), Set.copyOf(written).size());
    }

    @ParameterizedTest
    @MethodSource("entries")
    void namesOnlyCounterpartsAvailableInTheOtherLanguage(JsonNode entry) {
        BuiltInRule rule = new RuleCatalog().rule(RuleId.written(entry.required("rule").asString()).orElseThrow())
            .orElseThrow();
        Language other = "en".equals(rule.languages()) ? Language.POLISH : Language.ENGLISH;
        RuleSelection selected = RuleSelection.of(
            new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), other)
        );
        assertFalse(entry.required("reason").asString().isBlank());
        LanguageToolCatalog grammar = new LanguageToolCatalog(other);
        for (JsonNode counterpart : entry.required("counterparts")) {
            String identity = counterpart.asString();
            boolean available = identity.startsWith(CATEGORY)
                ? grammar.rules().stream().anyMatch(
                    candidate -> candidate.category().equals(identity.substring(CATEGORY.length()))
                ) : selected.contains(RuleId.written(identity).orElseThrow());
            assertTrue(available, identity + " for " + other.label());
        }
    }

    private static List<JsonNode> entries() {
        return new CarriedJson("language-parity").parsed()
            .valueStream().toList();
    }

    @ParameterizedTest
    @MethodSource("entries")
    void backsEachDocumentedCounterpartWithAPairedBehavior(JsonNode entry) {
        String primary = entry.required("rule").asString();
        List<JsonNode> examples = JsonMapper.shared().readTree(
            new CarriedResource("/parity/rule-examples.json").text()
        ).valueStream().toList();
        for (JsonNode counterpart : entry.required("counterparts")) {
            assertTrue(
                examples.stream().anyMatch(example -> paired(example, primary, counterpart.asString())),
                primary + " -> " + counterpart.asString()
            );
        }
    }

    private static boolean paired(JsonNode example, String primary, String counterpart) {
        String english = identity(example, "en");
        String polish = identity(example, "pl");
        boolean englishMatched = primary.equals(english) && counterpart(polish, counterpart, Language.POLISH);
        boolean polishMatched = primary.equals(polish) && counterpart(english, counterpart, Language.ENGLISH);
        return englishMatched || polishMatched;
    }

    private static String identity(JsonNode example, String language) {
        return example.required(example.has("rule") ? "rule" : language + "Rule").asString();
    }

    private static boolean counterpart(String actual, String expected, Language language) {
        if (!expected.startsWith(CATEGORY)) {
            return expected.equals(actual);
        }
        return new LanguageToolCatalog(language).rules().stream().anyMatch(
            rule -> rule.id().toString().equals(actual) && rule.category().equals(expected.substring(CATEGORY.length()))
        );
    }
}
