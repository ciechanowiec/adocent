package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Verbs of singular subjects and genuine plural antecedents at the upstream
 * {@code RELATIVE_CLAUSE_AGREEMENT} boundary.
 */
class SingularSubjectVerbTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "RELATIVE_CLAUSE_AGREEMENT");

    @Test
    void omitsTheVerbOfASingularSubject(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The treaty names who is liable for each loss."));
    }

    @Test
    void omitsTheVerbOfASingularSubjectInTheMiddleOfAParagraph(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Each release has an owner. The policy names who is responsible for it.")
        );
    }

    @Test
    void retainsAPluralNounAfterADeterminer(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The names who is responsible are listed below."));
    }

    @Test
    void retainsAPluralNounAfterAnAdjective(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "Big names who is famous attended the opening."));
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
