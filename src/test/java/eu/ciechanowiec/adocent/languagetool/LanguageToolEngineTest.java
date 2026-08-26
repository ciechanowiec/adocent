package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
    void leavesNoRuleOfTheLanguageSwitchedOff(Language language) {
        JLanguageTool started = new LanguageToolEngine().startedFor(language);
        assertFalse(started.getAllActiveRules().isEmpty());
        assertTrue(
            started.getAllRules().stream()
                .filter(Rule::isDefaultOff)
                .allMatch(rule -> active(started, rule))
        );
    }

    private static boolean active(JLanguageTool started, Rule declared) {
        return started.getAllActiveRules().stream()
            .anyMatch(rule -> rule.getId().equals(declared.getId()));
    }
}
