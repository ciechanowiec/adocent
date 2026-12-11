package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A participle describing the noun after it doesn't repeat the gerund before it.
 */
class AttributiveParticipleTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "REPEATED_VERBS");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The attachment retains its source ownership, including included files.",
            "Archive findings retain the field location, including included bibliographies."
        }
    )
    void readsAParticipleBeforeANounAsItsModifier(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Tom has decided he's not going go to Boston next summer.",
            "Sally, I want wanted to congratulate you on your promotion.",
            "The script keeps including included."
        }
    )
    void retainsRepeatedVerbs(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
