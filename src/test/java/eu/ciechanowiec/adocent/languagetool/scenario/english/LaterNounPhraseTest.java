package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Temporal noun phrases and genuine references to the second of two items.
 */
class LaterNounPhraseTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "THE_LATER_LATTER");

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The policy used through the later releases is `sample-mode`.",
            "The archive stores records the later releases read.",
            "The archive stores settings the later releases consume.",
            "The revised behavior appears in the later releases.",
            "The archive stores examples the later releases can reuse.",
            "The later releases introduced changes.",
            "The later releases fix bugs.",
            "The later works take longer.",
            "The report is about the later releases.",
            "The report is about the later causes of the failure.",
            "The later releases produce output.",
            "The records are inputs the _later releases_ consume.",
            "The records are inputs the later\nreleases consume.",
            "We begin here. The policy used through the later releases is clear.",
            "The records are inputs the later xref:#release[releases] consume.\n\n[[release]]A release is a version."
        }
    )
    void preservesTemporalNounPhrases(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The former test was easy, but the later was difficult.",
            "The former handles input, while the later processes results.",
            "The former reads files and the later writes reports.",
            "The former fails, but the later works fine.",
            "The former is stable, and the later causes problems occasionally.",
            "The former uses files, and the later changes settings.",
            "The former is simple, but the later needs more work.",
            "The former wins and the later loses.",
            "I prefer the later of the two options.",
            "The former is broken, but the later works.",
            "We stop before the later works fine.",
            "The President acts on the later's advice."
        }
    )
    void retainsGenuineSecondItemCorrections(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }

    /*
     * A preceding verb can introduce either an object or a clause. The bounded exception does not
     * settle that attachment, so these otherwise valid phrases retain the upstream verdict.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "The report covers the later releases.",
            "The report describes the later causes of the failure."
        }
    )
    void leavesUnclassifiedVerbAttachmentsToTheUpstreamRule(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }
}
