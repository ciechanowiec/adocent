package eu.ciechanowiec.adocent.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EffectiveRegistryTest {

    private static final int BUILT_IN_RULES = 150;

    @Test
    void holdsEveryBuiltInRuleWhenNothingOpenContributes() {
        assertEquals(BUILT_IN_RULES, new EffectiveRegistry(new RuleCatalog()).rules().size());
    }

    @Test
    void marksABuiltInRuleWithItsOrigin() {
        assertEquals(
            Optional.of(RuleOrigin.BUILT_IN),
            new EffectiveRegistry(new RuleCatalog()).originOf(new RuleId("Prose", "Repetition"))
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
        RegisteredRule custom = new RegisteredRule(
            new RuleId("Project", "NoShouting"), RuleOrigin.PROJECT, Set.of(Language.ENGLISH)
        );
        EffectiveRegistry registry = new EffectiveRegistry(new RuleCatalog(), List.of(custom));
        assertEquals(BUILT_IN_RULES + 1, registry.rules().size());
        assertEquals(
            Optional.of(RuleOrigin.PROJECT), registry.originOf(new RuleId("Project", "NoShouting"))
        );
    }

    /*
     * A built-in rule declaring one language is registered as declaring that one. The registry is what
     * a configuration check asks about applicability, so a rule registered as applying everywhere would
     * be a rule no entry under a language could ever be refused for.
     */
    @Test
    void registersABuiltInRuleWithTheLanguagesItDeclares() {
        RegisteredRule found = new EffectiveRegistry(new RuleCatalog())
            .rule(new RuleId("English", "AmericanSpelling"))
            .orElseThrow();
        assertTrue(found.appliesTo(Language.ENGLISH));
        assertFalse(found.appliesTo(Language.POLISH));
    }

    @Test
    void registersARuleDeclaringNoLanguageAsApplyingToBoth() {
        RegisteredRule found = new EffectiveRegistry(new RuleCatalog())
            .rule(new RuleId("Structure", "SectionNesting"))
            .orElseThrow();
        assertEquals(Set.of(Language.ENGLISH, Language.POLISH), found.languages());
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
