package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Omitted-object relative clauses and missing {@code of} errors at the first upstream pattern's
 * boundary.
 */
class RelativeOneTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "IF_OF");

    @Test
    void omitsBareOneBeforeANominalSubjectAndFiniteVerb(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The plugin is one the project owner requires for every installation."
            )
        );
    }

    @Test
    void omitsTheRelativeClauseAroundReferenceAndFootnoteMarkup(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The plugin at xref:#origin[the origin] is one the vendor requires,"
                    + "footnote:evidence[The vendor requires it.] and it purges the cache."
            )
        );
    }

    @Test
    void omitsBareOneBeforeANominalSubjectAndModalVerb(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "The plugin is one the project owner may require later.")
        );
    }

    @Test
    void retainsBareOneBeforeANounPhrase(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "She is one the most talented students I know."));
    }

    @Test
    void retainsTheExplicitIfAndOffTypos(@TempDir Path workspace) {
        assertEquals(
            2,
            findings(
                workspace,
                """
                    She is one if the most talented students here.

                    She is one off the most talented students here.
                    """
            )
        );
    }

    @Test
    void retainsAnotherPatternOfTheRule(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "After a couple days, they became bored."));
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
