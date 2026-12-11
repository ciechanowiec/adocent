package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Coordinated noun modifiers and genuine singular-head agreement errors at the upstream
 * {@code MANY_NN} and {@code MANY_NN_U} boundaries.
 */
class CoordinatedNounModifiersTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "MANY_NN");

    private static final RuleId UNCOUNTABLE = RuleId.of("LanguageTool", "MANY_NN_U");

    private static final String CONTEXT
        = " between March and May, and the May column covers twenty days.";

    @Test
    void omitsCoordinatedModifiersBeforeAPluralHead(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Several redirect and error counts rose sharply" + CONTEXT)
        );
    }

    @Test
    void omitsAnAmpersandCoordinationBeforeAPluralHead(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Several redirect & error counts rose sharply" + CONTEXT)
        );
    }

    @Test
    void omitsTheCoordinatedModifiersInsideAListItem(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                ". Several redirect and error counts rose sharply"
                    + CONTEXT
                    + "footnote:evidence[Supporting evidence.]"
            )
        );
    }

    @Test
    void retainsASingularNounWithoutCoordination(@TempDir Path workspace) {
        assertEquals(
            1,
            findings(
                workspace,
                "Several redirect occurred" + CONTEXT + " The Zzzxqq report arrived."
            )
        );
    }

    @Test
    void retainsACoordinatedSingularHead(@TempDir Path workspace) {
        assertEquals(
            1,
            findings(workspace, "Several redirect and error count rose sharply" + CONTEXT)
        );
    }

    @Test
    void omitsACommaSeriesOfModifiersBeforeAPluralHead(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Several redirect, timeout, and error counts rose sharply" + CONTEXT)
        );
    }

    @Test
    void omitsUncountableModifiersInACommaSeriesBeforeAPluralHead(@TempDir Path workspace) {
        assertEquals(
            0,
            uncountable(workspace, "Many small software, hardware, and consulting firms lack a release process.")
        );
    }

    @Test
    void omitsTheUncountableSeriesInTheMiddleOfAParagraph(@TempDir Path workspace) {
        assertEquals(
            0,
            uncountable(
                workspace,
                "The survey covered three regions. Many small furniture, toy, and textile makers export "
                    + "through one broker."
            )
        );
    }

    @Test
    void retainsAnUncountableHead(@TempDir Path workspace) {
        assertEquals(1, uncountable(workspace, "Many small software is unmaintained."));
    }

    @Test
    void retainsAnUncountableCommaSeriesWithASingularHead(@TempDir Path workspace) {
        assertEquals(
            1,
            uncountable(workspace, "Many small software, hardware, and consulting firm lacks a release process.")
        );
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }

    private static long uncountable(Path workspace, String prose) {
        return new EnglishFindings(workspace, UNCOUNTABLE).count(prose);
    }
}
