package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default English and Polish verdicts distinguish committed errors from draft warnings.
 */
class CommittedArchiveCommandTest {

    private static final String LINT = "lint";

    private static final String JSON = "--json";

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesIncludedLocationsAndDraftWarningExit(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String document = ArchivedSourceProject.document(language);
        Outcome control = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, control.code());
        assertEquals(0, LintAnswer.findings(control.output()).size());
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        int line = ArchivedSourceProject.fieldLine(original, "Archived as");
        GitCommand git = new GitCommand(root);
        git.said("rm", "--cached", "--", ARCHIVE);
        git.said("commit", "-q", "-m", "Leave archive uncommitted");
        assertFinding(run.perform(LINT, document, JSON), false, line);
        assertPlain(run.perform(LINT, document), false, line);
        git.said("add", "--", ARCHIVE);
        assertFinding(run.perform(LINT, document, JSON), false, line);
        Files.writeString(included, original + "\n");
        assertFinding(run.perform(LINT, document, JSON), true, line);
        assertPlain(run.perform(LINT, document), true, line);
        git.said("add", "--", INCLUDED);
        assertFinding(run.perform(LINT, document, JSON), true, line);
        git.said("commit", "-q", "-m", "Record document and archive");
        Outcome restored = run.perform(LINT, document, JSON);
        assertEquals(ExitCode.COMPLETED, restored.code(), restored.output() + restored.diagnostics());
        assertEquals(control.output(), restored.output());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void gitReadFailureIsOperationalAndNeverAWarning(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Files.delete(root.resolve(".git/objects").resolve(objectPath(root)));
        Outcome result = run.perform(LINT, ArchivedSourceProject.document(language), JSON);
        assertEquals(ExitCode.FAILED, result.code());
        assertTrue(result.silentOnStandardOutput());
        assertTrue(result.diagnostics().contains("Git committed-source evidence could not be read"));
    }

    /*
     * The commit HEAD names is taken away rather than HEAD itself. A repository whose HEAD names
     * nothing is no repository to Git at all, and the lint preflight, which asks Git about ignored
     * paths before any source is read, would report that instead of the read this test is about.
     */
    private static String objectPath(Path root) {
        String head = IsolatedAccount.configured().git()
            .required(root, "The test could not read HEAD", List.of("rev-parse", "HEAD"))
            .output()
            .strip();
        return head.substring(0, 2) + "/" + head.substring(2);
    }

    private static void assertFinding(Outcome result, boolean draft, int line) {
        assertEquals(
            draft ? ExitCode.COMPLETED : ExitCode.ERROR_FINDINGS,
            result.code(),
            result.output() + result.diagnostics()
        );
        JsonNode findings = LintAnswer.findings(result.output());
        assertEquals(1, findings.size(), result.output());
        JsonNode finding = findings.get(0);
        assertEquals(draft ? "Source.GitPinnedDraft" : "Source.GitPinned", finding.get("rule").asString());
        assertEquals(draft ? "warning" : "error", finding.get("severity").asString());
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(line, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
    }

    private static void assertPlain(Outcome result, boolean draft, int line) {
        assertEquals(draft ? ExitCode.COMPLETED : ExitCode.ERROR_FINDINGS, result.code());
        assertTrue(result.output().contains(draft ? "Source.GitPinnedDraft" : "Source.GitPinned"));
        assertTrue(result.output().contains(INCLUDED));
        assertTrue(result.output().contains("  %d:1".formatted(line)));
    }
}
