package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InitializationCommandTest {

    private static final String INIT = "init";

    private static final String LINT = "lint";

    private static final String GUIDELINE = "README-guideline-writing.adoc";

    private static final String DOCUMENT = "README.adoc";

    private static final String SYNCHRONIZED = "Synchronized the project files with adocent ";

    /*
     * A repository without a commit is set up, and its report draws the files rather than listing the
     * ones the run wrote. Once it has a commit, a later run synchronizes it and names what changed.
     */
    @Test
    @SneakyThrows
    void setsAnExistingRepositoryUpAndThenReportsWhatItSynchronized(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Outcome outcome = run.perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains("Set up adocent in " + workspace.getFileName()), outcome.output());
        assertTrue(outcome.output().contains("│   ├── adocent.yaml"), outcome.output());
        assertTrue(outcome.output().contains("Set up with adocent "), outcome.output());
        assertTrue(outcome.output().contains(": 12 files created"), outcome.output());
        assertFalse(outcome.output().contains(SYNCHRONIZED), outcome.output());
        assertTrue(outcome.diagnostics().isEmpty());
        Outcome again = run.perform(INIT);
        assertTrue(again.output().contains("already match adocent "), again.output());
        assertTrue(again.output().contains(": 12 unchanged"), again.output());
        Files.writeString(workspace.resolve(GUIDELINE), "{}\n");
        Outcome synced = run.perform(INIT);
        assertTrue(synced.output().contains(SYNCHRONIZED), synced.output());
        assertTrue(synced.output().contains(": 1 updated, 11 unchanged"), synced.output());
    }

    @Test
    void describesItselfByTheCommandThatWasWritten() {
        assertEquals(INIT, new InitRequest().description());
    }

    @Test
    void setsANewProjectUpOutsideAGitRepository(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        String output = outcome.output();
        assertTrue(output.contains("Created a new adocent project in " + workspace.getFileName()), output);
        assertTrue(output.contains("Git repository, initial commit "), output);
        assertTrue(output.contains("  " + workspace.toAbsolutePath().normalize() + "/\n"), output);
        assertTrue(output.contains("├── .adocent/"), output);
        assertTrue(output.contains("your document: start writing here"), output);
        assertTrue(output.contains("adocent lint README.adoc"), output);
        assertTrue(output.contains(": 13 files created"), output);
        assertFalse(output.contains(SYNCHRONIZED), output);
        assertTrue(Files.isRegularFile(workspace.resolve(DOCUMENT)));
    }

    /*
     * The template is what a new project starts writing in, so it passes lint under the configuration
     * written beside it, the fragment rules included, before the author changes a word of it.
     */
    @Test
    void writesAReadmeTemplateThatLintPasses(@TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.perform(INIT);
        assertFalse(Files.exists(workspace.resolve(".adocent/wording.json")));
        assertFalse(Files.exists(workspace.resolve(".adocent/wording.schema.json")));
        assertFalse(Files.exists(workspace.resolve(".adocent/adocent.schema.json")));
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
    }

    @Test
    void rejectsALegacySchemaOutsideTheAllowedLayout(@TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.perform(INIT);
        run.file(".adocent/adocent.schema.json");
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(".adocent/adocent.schema.json"), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void stopsLintWhenGitTracksAPathEveryProjectIgnores(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.perform(INIT);
        run.withoutFragmentRules();
        run.document(DOCUMENT);
        Files.writeString(workspace.resolve(".gitignore"), "!README.pdf\n", StandardOpenOption.APPEND);
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("README.pdf"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("Run 'adocent init'"), outcome.diagnostics());
        run.perform(INIT);
        assertEquals(ExitCode.COMPLETED, run.perform(LINT, DOCUMENT).code());
    }

    @Test
    @SneakyThrows
    void stopsLintWhenTheGitAttributesWereChanged(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.perform(INIT);
        run.withoutFragmentRules();
        run.document(DOCUMENT);
        Files.writeString(workspace.resolve(".gitattributes"), "* text=auto\n");
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(".gitattributes"), outcome.diagnostics());
    }

    @Test
    void stopsLintOutsideAGitRepositoryWithAHintToInitialize(@TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Run 'adocent init'"), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void asksNothingAndDownloadsNothingOnASecondRun(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.perform(INIT);
        Files.writeString(workspace.resolve(GUIDELINE), "{}\n");
        Outcome outcome = run.perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertNotEquals("{}\n", Files.readString(workspace.resolve(GUIDELINE)));
    }

    @Test
    @SneakyThrows
    void letsLintProceedPastThePreflightOnceInitialized(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.perform(INIT);
        run.withoutFragmentRules();
        run.document(DOCUMENT);
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertFalse(outcome.silentOnStandardOutput());
    }

    @Test
    @SneakyThrows
    void stopsLintWhenAControlledFileWasChanged(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.perform(INIT);
        run.document(DOCUMENT);
        Files.writeString(workspace.resolve(GUIDELINE), "{}\n");
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertTrue(outcome.diagnostics().contains(GUIDELINE));
        assertTrue(outcome.diagnostics().contains("Run 'adocent init'"));
    }

    @Test
    @SneakyThrows
    void stopsLintWhenTheRepositoryWasNeverInitialized(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Run 'adocent init'"));
    }
}
