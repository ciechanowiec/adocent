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

    private static final String SCHEMA = ".adocent/adocent.schema.json";

    private static final String DOCUMENT = "README.adoc";

    @Test
    void completesAndReportsWhatItWrote(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains("Synchronized the project files with adocent "), outcome.output());
        assertTrue(outcome.output().contains(": 10 created"), outcome.output());
        assertTrue(outcome.output().contains(".adocent/adocent.yaml"), outcome.output());
        Outcome again = new CommandRun(workspace).perform(INIT);
        assertTrue(again.output().contains("already match adocent "), again.output());
        assertTrue(again.output().contains(": 10 unchanged"), again.output());
        assertTrue(outcome.diagnostics().isEmpty());
    }

    @Test
    void describesItselfByTheCommandThatWasWritten() {
        assertEquals(INIT, new InitRequest().description());
    }

    @Test
    void setsANewProjectUpOutsideAGitRepository(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Created a Git repository"), outcome.output());
        assertTrue(outcome.output().contains("Committed "), outcome.output());
        assertTrue(outcome.output().contains("├── .adocent/"), outcome.output());
        assertTrue(outcome.output().contains(": 11 created"), outcome.output());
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
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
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
        Files.writeString(workspace.resolve(SCHEMA), "{}\n");
        Outcome outcome = run.perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertNotEquals("{}\n", Files.readString(workspace.resolve(SCHEMA)));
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
        Files.writeString(workspace.resolve(SCHEMA), "{}\n");
        Outcome outcome = run.perform(LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertTrue(outcome.diagnostics().contains(SCHEMA));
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
