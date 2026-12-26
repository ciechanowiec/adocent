package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Determiners establish attributive participles even when noun-phrase chunk boundaries are wrong.
 */
class DeterminedParticipleTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "NEEDS_FIXED");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Save a required output with the sample files.",
            "Save the required output with the sample files.",
            "Save its required output with the sample files.",
            "Save a required input with the sample files.",
            "Save a _required output_ with the sample files.",
            "The exercise requires a diagram and a required output in PDF format.",
            "The exercise requires a diagram and a required output with the sample files."
        }
    )
    void acceptsADeterminedParticipleModifyingANoun(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The machine needs fixed.", "The door requires painted.",
            "The gate needed closed.", "The gate wanted painted.", "The mechanism required reset.",
            "The door has needed painted.", "The parcel has required put on the shelf."
        }
    )
    void retainsAParticipleComplementWithoutToBe(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
