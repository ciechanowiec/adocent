package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bare nominal objects retain their participles without silencing genuine passive complements.
 */
class BareParticipleTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "NEEDS_FIXED");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Save required output with the sample files.",
            "Store required output with the sample files.",
            "Retain required input with the sample files.",
            "Include required output with the sample files.",
            "Export required output with the sample files.",
            "Save required shot with the sample files.",
            "Store required spread with the sample files.",
            "The clerk saves required output with the sample files.",
            "The clerk stored required output with the sample files.",
            "They stored required output with the sample files.",
            "The clerk had stored required output with the sample files.",
            "The clerk is storing required output with the sample files.",
            "Save required _output_ with the sample files.",
            "Save required https://example.org/result[output] with the sample files.",
            "Save required\noutput with the sample files."
        }
    )
    void acceptsBareNounsGovernedByLexicalVerbs(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The machine needs fixed.",
            "The door requires painted.",
            "The parcel has required put on the shelf.",
            "The scene has needed shot in daylight.",
            "The store needed shot from above.",
            "Save required painted with the sample files.",
            "Save needs output with the sample files."
        }
    )
    void retainsMatchesWithoutAnEstablishedParticipleObject(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
