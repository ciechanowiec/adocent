package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import org.junit.jupiter.api.Test;

/*
 * Whether a written name names a rule, asked of the two groups that answer differently: the registry
 * answers for a built-in or a custom rule, and the pinned engine answers for an upstream one.
 */
class RuleNamesTest {

    @Test
    void knowsARuleTheRegistryCarries() {
        assertTrue(named().knows("Readability.Index"));
    }

    @Test
    void knowsNoNameTheRegistryDoesNotCarry() {
        assertFalse(named().knows("Readability.NoSuchRule"));
    }

    @Test
    void knowsNoNameThatIsNotWrittenAsARuleIdAtAll() {
        assertFalse(named().knows("readability"));
    }

    @Test
    void asksThePinnedEngineAboutAnUpstreamName() {
        assertTrue(named().knows("LanguageTool.EN_A_VS_AN"));
    }

    @Test
    void knowsNoUpstreamNameThePinnedEngineDoesNotDeclare() {
        assertFalse(named().knows("LanguageTool."));
    }

    private static RuleNames named() {
        return new RuleNames(new EffectiveRegistry(new RuleCatalog()));
    }
}
