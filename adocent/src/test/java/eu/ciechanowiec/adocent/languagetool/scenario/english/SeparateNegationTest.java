package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A negation closing its own clause before the verb a negative pronoun is the object of. A finite verb
 * between the negated verb and the pronoun proves the two clauses, and anything else keeps the finding.
 */
class SeparateNegationTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "DOUBLE_NEGATIVE");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "A module whose login phase didn't succeed contributes nothing.",
            "Tests that don't fail prove nothing.",
            "A request that doesn't match returns nothing."
        }
    )
    void omitsANegativePronounOfTheNextClause(String sentence, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(sentence));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Nobody told me nothing.", "I didn't see nothing."})
    void reportsADoubleNegativeInOneClause(String sentence, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(sentence));
    }
}
