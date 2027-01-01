package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.rules.Rule;

class LanguageToolAvailabilityTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void pinsTheAbsenceOfGoalSpecificToneRules(Language language) {
        List<Rule> declared = LanguageToolEngine.startedFor(language).getAllRules();
        assertFalse(declared.isEmpty());
        assertTrue(declared.stream().noneMatch(Rule::isGoalSpecific));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "DATE_FUTURE_VERB_PAST", "DATE_NEW_YEAR", "EN_DATE_WEEKDAY_CURRENTYEAR", "APOSTROPHE_S",
            "POSSESSIVE_APOSTROPHE", "IN_ORDER_TO", "ABLE_TO_PASSIVE", "DASH_RULE", "PASSIVE_VOICE",
            "REP_PASSIVE_VOICE", "EN_COMPOUNDS",
            "EN_DIACRITICS_REPLACE_ORTHOGRAPHY"
        }
    )
    void omitsDeclaredRulesWithoutAReachableNormalPattern(String identifier) {
        LanguageToolCatalog catalog = new LanguageToolCatalog(Language.ENGLISH);
        assertTrue(catalog.rule(identifier).isPresent());
        assertFalse(catalog.available().contains(RuleId.of("LanguageTool", identifier)));
    }

    @Test
    void omitsPolishPatternsExcludedBeforeMatching() {
        Set<RuleId> available = new LanguageToolCatalog(Language.POLISH).available();
        assertFalse(available.contains(RuleId.of("LanguageTool", "PL_ELLIPSIS")));
        assertFalse(available.contains(RuleId.of("LanguageTool", "PL_WORD_REPEAT")));
        assertTrue(available.contains(RuleId.of("LanguageTool", "MORFOLOGIK_RULE_PL_PL")));
    }

    @Test
    void retainsReviewedReplacementParents() {
        Set<RuleId> available = new LanguageToolCatalog(Language.ENGLISH).available();
        assertTrue(available.contains(RuleId.of("LanguageTool", "EN_SIMPLE_REPLACE")));
        assertTrue(available.contains(RuleId.of("LanguageTool", "EN_US_SIMPLE_REPLACE")));
    }

    @Test
    void countsSeveralActivePatternsAsOneRuleIdentity() {
        String identifier = "ARROWS";
        List<Rule> patterns = LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
            .filter(rule -> identifier.equals(rule.getId())).toList();
        assertTrue(patterns.size() > 1);
        assertEquals(
            1,
            new LanguageToolCatalog(Language.ENGLISH).available().stream()
                .filter(rule -> identifier.equals(rule.name())).count()
        );
    }

    @Test
    void retainsTheUpstreamCategoryActivationBoundary() {
        List<Rule> inactive = LanguageToolEngine.startedFor(Language.ENGLISH).getAllRules().stream()
            .filter(rule -> rule.getCategory().isDefaultOff() && !rule.isDefaultOff()).toList();
        assertFalse(inactive.isEmpty());
        Set<RuleId> available = new LanguageToolCatalog(Language.ENGLISH).available();
        assertTrue(
            inactive.stream().map(LanguageToolRule::of).map(LanguageToolRule::id).noneMatch(available::contains)
        );
    }
}
