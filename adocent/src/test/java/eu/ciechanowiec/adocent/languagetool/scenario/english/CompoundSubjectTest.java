package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A plural noun led by a noun modifier is the subject of the verb after it, not a verb wanting to.
 */
class CompoundSubjectTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "ATD_VERBS_TO_COLLOCATION");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Unknown named character references retain their written form.",
            "Local `xref` and angle references retain exact Unicode targets."
        }
    )
    void readsANounModifiedPluralAsTheSubject(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Tom refused tell the police officer his name.",
            "The character reference retain their form.",
            "He references retain the files.",
            "The character references be checked twice."
        }
    )
    void retainsAMissingPrepositionAfterAVerb(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
