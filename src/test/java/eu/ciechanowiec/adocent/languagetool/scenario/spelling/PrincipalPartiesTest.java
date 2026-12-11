package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngine;
import eu.ciechanowiec.adocent.languagetool.scenario.english.EnglishFindings;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.rules.Rule;

/**
 * The plural of the noun principal read as a misspelled principle.
 *
 * <p>The fifth pattern of {@code IN_PRINCIPAL} reads every plural principal within a word after
 * {@code against}, a form of {@code violate} or {@code compromise}, or {@code moral} as the word
 * principle. Principals also name the parties an access check is made for, so the pattern is outside the
 * normal scope, while the patterns reading a fixed phrase stay checked.
 */
class PrincipalPartiesTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "IN_PRINCIPAL");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Every read and write through the session is evaluated against the principals held by the"
                + " `AuthInfo`.",
            "Every token is checked against the principals of the subject."
        }
    )
    void leavesThePrincipalsOfAnAccessCheck(String sentence, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(sentence));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "In principal, the migration is straightforward.",
            "The document states the basic principals of the design."
        }
    )
    void stillReportsTheFixedPhrasesOfTheOtherPatterns(String sentence, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(sentence));
    }

    @Test
    void excludesOnlyTheFifthPatternBeforeMatching() {
        List<String> active = LanguageToolEngine.startedFor(Language.ENGLISH).getAllActiveRules().stream()
            .filter(rule -> RULE.name().equals(rule.getId())).map(Rule::getFullId).toList();
        assertFalse(active.contains("IN_PRINCIPAL[5]"), active.toString());
        assertTrue(active.contains("IN_PRINCIPAL[1]"), active.toString());
        assertTrue(new LanguageToolCatalog(Language.ENGLISH).available().contains(RULE));
    }
}
