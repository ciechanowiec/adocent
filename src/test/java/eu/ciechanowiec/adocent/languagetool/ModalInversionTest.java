package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Inverted modal subjects and genuine non-base-form verbs at the upstream {@code MD_BASEFORM}
 * boundary.
 */
class ModalInversionTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "MD_BASEFORM");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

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
        return new LanguageToolCheck(parsed(workspace, "= Title%n%n" + prose), NOTHING)
            .raised()
            .stream()
            .filter(finding -> RULE.equals(finding.rule()))
            .count();
    }

    @SneakyThrows
    private static Document parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
    }
}
