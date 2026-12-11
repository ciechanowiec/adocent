package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The noun phrase {@code the low end} and the attributive adjective at the upstream
 * {@code HIGH_END_HYPHEN} boundary.
 */
class NominalEndTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "HIGH_END_HYPHEN");

    @Test
    void omitsTheSubjectOfAVerb(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The low end holds one cheap product."));
    }

    @Test
    void omitsTheSubjectOfAVerbFollowedByAnAdverb(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The stock moves fast. The low end sells quickly."));
    }

    @Test
    void retainsTheAdjectiveBeforeANoun(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "They sell a low end product to schools."));
    }

    @Test
    void retainsTheAdjectiveBeforeAPluralNounThatCouldBeAVerb(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The low end services grow every year."));
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
