package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Coordinated noun modifiers and genuine singular-head agreement errors at the upstream
 * {@code MANY_NN} boundary.
 */
class CoordinatedNounModifiersTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "MANY_NN");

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

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
