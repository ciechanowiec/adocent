package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Inverted modal subjects and genuine non-base-form verbs at the upstream {@code MD_BASEFORM}
 * boundary.
 */
class ModalInversionTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "MD_BASEFORM");

    @Test
    void omitsAProductNameSubjectBeforeTheBasePredicate(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(workspace, "Can Authenticated Origin Pulls be enforced at the origin?")
        );
    }

    @Test
    void omitsAGenericModifiedSubjectBeforeTheBasePredicate(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "Can required changes be applied before release?"));
    }

    @Test
    void omitsAModalInversionInsideTheReportListShape(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                """
                    . Questions
                    ..
                    """
                    + "... can Authenticated Origin Pulls be enforced at xref:#origin[the origin],"
                    + " so that it accepts the client certificate,"
            )
        );
    }

    @Test
    void omitsAPastParticipleModifierBeforeAnotherBasePredicate(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "Can delivered packages arrive tomorrow?"));
    }

    @Test
    void retainsADeclarativePastFormAfterAModal(@TempDir Path workspace) {
        assertEquals(
            1,
            findings(workspace, "We can delivered packages tomorrow. The Zzzxqq report arrived.")
        );
    }

    @Test
    void retainsAnotherDeclarativePastFormAfterAModal(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "They can installed software today."));
    }

    @Test
    void retainsAnIncompleteQuestionWithNoBasePredicate(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "Can delivered packages tomorrow?"));
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
