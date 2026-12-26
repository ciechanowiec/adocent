package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The head of a determined noun phrase and the verb of a name that disagrees with it, at the
 * upstream {@code HE_VERB_AGR} boundary. Each reading that keeps a match is read on its own: a head
 * no determiner introduces, a phrase the sentence gives no other predicate, and a head the
 * dictionary holds to be a verb alone.
 */
class NominalHeadTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "HE_VERB_AGR");

    private static final String MEASURED = " on 2026-08-18 measured 3.4 MB for the home pages.";

    @Test
    void omitsAHeadADeterminerIntroducesPastAName(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The separate Test Page capture" + MEASURED));
    }

    @Test
    void omitsAHeadStandingNextToTheFiniteVerb(@TempDir Path workspace) {
        assertEquals(
            0, findings(workspace, "The separate Test Page capture measured the weight of the page.")
        );
    }

    @Test
    void retainsAHeadNoDeterminerIntroduces(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "Test Page capture" + MEASURED));
    }

    @Test
    void retainsAPhraseTheSentenceGivesNoOtherPredicate(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The separate Test Page capture on 2026-08-18."));
    }

    @Test
    void retainsAHeadTheDictionaryHoldsToBeAVerbAlone(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The separate Test Page verify" + MEASURED));
    }

    @Test
    void retainsANameWhoseVerbDisagreesWithIt(@TempDir Path workspace) {
        assertEquals(
            1, findings(workspace, "Herman write the summary and sends it to the reviewer.")
        );
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
