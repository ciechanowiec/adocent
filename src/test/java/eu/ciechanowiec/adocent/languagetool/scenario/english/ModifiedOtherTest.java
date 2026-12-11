package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A participle describing the plural noun after {@code other} doesn't leave that noun missing.
 */
class ModifiedOtherTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "SEVERAL_OTHER");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The export preserves the plus protection and all other quoted characters.",
            "The parser keeps many other named anchors."
        }
    )
    void readsAParticipleBeforeAPluralNounAsItsModifier(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(strings = "Several other quoted.")
    void retainsAMissingNoun(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
