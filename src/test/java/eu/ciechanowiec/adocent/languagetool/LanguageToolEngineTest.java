package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.Rule;

class LanguageToolEngineTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void startsOneEngineForALanguageAndKeepsIt(Language language) {
        assertSame(
            new LanguageToolEngine().startedFor(language),
            new LanguageToolEngine().startedFor(language)
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void admitsDefaultOffRulesWithinTheNormalPatternScope(Language language) {
        JLanguageTool started = new LanguageToolEngine().startedFor(language);
        assertFalse(started.getAllActiveRules().isEmpty());
        assertTrue(
            started.getAllRules().stream()
                .filter(Rule::isDefaultOff)
                .filter(
                    rule -> !Set.of(
                        "AGREEMENT_THEIR_HIS", "PL_ELLIPSIS", "PL_WORD_REPEAT", "DATE_FUTURE_VERB_PAST",
                        "DATE_FUTURE_VERB_PAST_US",
                        "TIRED_INTENSIFIERS", "EN_REDUNDANCY_REPLACE", "IT_IS_OBVIOUS", "IN_ORDER_TO",
                        "APOSTROPHE_S", "POSSESSIVE_APOSTROPHE"
                    ).contains(rule.getId())
                )
                .allMatch(rule -> active(started, rule))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"APOSTROPHE_S", "POSSESSIVE_APOSTROPHE"})
    void excludesEveryApostrophePatternWhileRetainingItsCatalogEntry(String identifier) {
        assertTrue(new LanguageToolCatalog(Language.ENGLISH).rule(identifier).isPresent());
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .noneMatch(rule -> identifier.equals(rule.getId()))
        );
    }

    private static boolean active(JLanguageTool started, Rule declared) {
        return started.getAllActiveRules().stream()
            .anyMatch(rule -> rule.getId().equals(declared.getId()));
    }
}
