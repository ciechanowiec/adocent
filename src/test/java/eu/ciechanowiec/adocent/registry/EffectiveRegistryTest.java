package eu.ciechanowiec.adocent.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EffectiveRegistryTest {

    private static final int BUILT_IN_RULES = 145;

    @Test
    void holdsEveryBuiltInRuleWhenNothingOpenContributes() {
        assertEquals(BUILT_IN_RULES, new EffectiveRegistry(new RuleCatalog()).rules().size());
    }

    @Test
    void marksABuiltInRuleWithItsOrigin() {
        assertEquals(
            Optional.of(RuleOrigin.BUILT_IN),
            new EffectiveRegistry(new RuleCatalog()).originOf(new RuleId("Prose", "Weasel"))
        );
    }

    @Test
    void knowsNoRuleOutsideTheRegistry() {
        assertEquals(
            Optional.empty(),
            new EffectiveRegistry(new RuleCatalog()).originOf(new RuleId("Project", "NoShouting"))
        );
    }

    @Test
    void holdsWhatTheOpenGroupsContribute() {
        RegisteredRule custom = new RegisteredRule(new RuleId("Project", "NoShouting"), RuleOrigin.PROJECT);
        EffectiveRegistry registry = new EffectiveRegistry(new RuleCatalog(), List.of(custom));
        assertEquals(BUILT_IN_RULES + 1, registry.rules().size());
        assertEquals(
            Optional.of(RuleOrigin.PROJECT), registry.originOf(new RuleId("Project", "NoShouting"))
        );
    }

    @Test
    void ordersEveryRuleByItsIdentifier() {
        List<RuleId> identifiers = new EffectiveRegistry(new RuleCatalog()).rules().stream()
            .map(RegisteredRule::id)
            .toList();
        assertEquals(identifiers.stream().sorted().toList(), identifiers);
    }

    @Test
    void namesEachOriginForTheCommandOutput() {
        assertEquals("languageTool", RuleOrigin.LANGUAGE_TOOL.label());
        assertEquals("builtIn", RuleOrigin.BUILT_IN.label());
        assertEquals("project", RuleOrigin.PROJECT.label());
        assertEquals("error", Severity.ERROR.label());
        assertEquals("warning", Severity.WARNING.label());
    }
}
