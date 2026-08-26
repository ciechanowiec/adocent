package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.languagetool.rules.RemoteRule;
import org.languagetool.rules.Rule;

/*
 * The catalog is read off the LanguageTool version this build pins, so these tests state what that
 * version really declares rather than what a stand-in was told to declare.
 */
class LanguageToolCatalogTest {

    private static final String SPELLING = "MORFOLOGIK_RULE_EN_US";

    @ParameterizedTest
    @EnumSource(Language.class)
    void declaresEveryRuleUnderItsOwnIdentifierOnce(Language language) {
        List<String> declared = new LanguageToolCatalog(language).rules().stream()
            .map(LanguageToolRule::upstreamId)
            .toList();
        assertFalse(declared.isEmpty());
        assertEquals(declared.stream().distinct().count(), declared.size());
    }

    /*
     * The catalog filters by category and by nothing else, which is only safe while the engine
     * declares no rule adocent must not run. That is a property of the pinned artifacts, so it is
     * held here against the engine itself rather than assumed in the catalog.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void declaresNoRuleAdocentCouldNotRun(Language language) {
        List<Rule> declared = new LanguageToolEngine().startedFor(language).getAllRules();
        assertFalse(declared.isEmpty());
        assertTrue(declared.stream().noneMatch(Rule::isPremium));
        assertTrue(declared.stream().noneMatch(RemoteRule.class::isInstance));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void exposesNoRuleFiledOutsideTheCategoriesTheSpecificationNames(Language language) {
        assertTrue(
            new LanguageToolCatalog(language).rules().stream()
                .allMatch(rule -> new LanguageToolCategories().holds(rule.category()))
        );
    }

    @Test
    void namesARuleTheWayAConfigurationFileNamesIt() {
        LanguageToolRule found = new LanguageToolCatalog(Language.ENGLISH).rule(SPELLING).orElseThrow();
        assertEquals(RuleId.of("LanguageTool", SPELLING), found.id());
        assertEquals("TYPOS", found.category());
        assertFalse(found.summary().isEmpty());
    }

    @Test
    void findsNoRuleUnderAnIdentifierThisReleaseDoesNotDeclare() {
        assertTrue(new LanguageToolCatalog(Language.ENGLISH).rule("NO_SUCH_RULE").isEmpty());
    }

    @Test
    void coversACategoryThatHoldsARuleOfTheLanguage() {
        assertTrue(new LanguageToolCatalog(Language.POLISH).covers("TYPOS"));
    }

    @Test
    void coversNoCategoryThisReleaseExposesNoRuleOf() {
        assertFalse(new LanguageToolCatalog(Language.ENGLISH).covers("CREATIVE_WRITING"));
    }
}
