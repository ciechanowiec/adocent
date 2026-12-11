package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Conditional compatibility is strict distribution data and names real rules on both sides.
 */
class LanguageToolPolicyTest {

    private static final String CATALOG = "languagetool-policy";

    private static final String CONDITIONAL = "unavailableWhileEnabled";

    @Test
    void namesExistingBuiltInAndUpstreamRulesWithoutDuplicatingDefaultExceptions() {
        JsonNode policy = new CatalogSample(CATALOG).parsed();
        Set<RuleId> upstream = Arrays.stream(Language.values())
            .flatMap(language -> new LanguageToolCatalog(language).available().stream())
            .collect(Collectors.toUnmodifiableSet());
        List<String> disabled = policy.get("disabledByDefault").valueStream()
            .map(entry -> entry.get("id").asString()).toList();
        List<JsonNode> entries = policy.get(CONDITIONAL).valueStream().toList();
        assertFalse(entries.isEmpty());
        assertEquals(entries.size(), entries.stream().map(entry -> entry.get("rule").asString()).distinct().count());
        for (JsonNode entry : entries) {
            assertCompatibleEntry(entry, upstream, disabled);
        }
        assertEquals(
            Set.of("HYPHEN_TO_EN", "LACZNIK_MYSLNIK"),
            entries.getFirst().get("ids").valueStream().map(JsonNode::asString).collect(Collectors.toSet())
        );
    }

    private static void assertCompatibleEntry(JsonNode entry, Set<RuleId> upstream, List<String> disabled) {
        RuleId builtIn = RuleId.written(entry.get("rule").asString()).orElseThrow();
        assertTrue(new RuleCatalog().rule(builtIn).isPresent());
        for (JsonNode id : entry.get("ids")) {
            assertTrue(upstream.contains(RuleId.of("LanguageTool", id.asString())), id.toString());
            assertFalse(disabled.contains(id.asString()), id.toString());
        }
    }

    @Test
    void requiresTheConditionalPolicySection() {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        catalog.remove(CONDITIONAL);
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rule", "ids", "reason"})
    void requiresTheConditionIdentitiesAndExplanation(String field) {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        ((ObjectNode) catalog.get(CONDITIONAL).get(0)).remove(field);
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"{}", "[{}]", "[{\"rule\":\"bad\",\"ids\":[\"ONE\"],\"reason\":\"Reason\"}]",
            "[{\"rule\":\"Markup.NoDashes\",\"ids\":[],\"reason\":\"Reason\"}]",
            "[{\"rule\":\"Markup.NoDashes\",\"ids\":[\"\"],\"reason\":\"Reason\"}]",
            "[{\"rule\":\"Markup.NoDashes\",\"ids\":[\"ONE\",\"ONE\"],\"reason\":\"Reason\"}]",
            "[{\"rule\":\"Markup.NoDashes\",\"ids\":[\"ONE\"],\"reason\":\"\"}]",
            "[{\"rule\":\"Markup.NoDashes\",\"ids\":[\"ONE\"],\"reason\":\"Reason\",\"extra\":true}]"}
    )
    void refusesMalformedOrExtensibleCompatibilityDefinitions(String entries) {
        ObjectNode catalog = (ObjectNode) new CatalogSample(CATALOG).parsed();
        catalog.set(CONDITIONAL, JsonMapper.shared().readTree(entries));
        assertThrows(FailedRunException.class, () -> new CatalogSample(CATALOG).validate(catalog.toString()));
    }
}
