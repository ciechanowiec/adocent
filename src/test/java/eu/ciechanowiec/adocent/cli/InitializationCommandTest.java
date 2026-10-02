package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InitializationCommandTest {

    private static final String INIT = "init";

    private static final String SCHEMA = ".adocent/adocent.schema.json";

    private static final String DOCUMENT = "README.adoc";

    @Test
    void completesAndReportsWhatItWrote(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(INIT);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains("Synchronized the project files with adocent "), outcome.output());
        assertTrue(outcome.output().contains(": 7 created"), outcome.output());
        assertTrue(outcome.output().contains(".adocent/adocent.yaml"), outcome.output());
        Outcome again = new CommandRun(workspace).perform(INIT);
        assertTrue(again.output().contains("already match adocent "), again.output());
        assertTrue(again.output().contains(": 7 unchanged"), again.output());
        assertTrue(outcome.diagnostics().isEmpty());
    }

    @Test
    void describesItselfByTheCommandThatWasWritten() {
        assertEquals(INIT, new InitRequest().description());
    }

    @Test
    void refusesToRunOutsideAGitRepository(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(INIT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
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
        Outcome outcome = run.perform("lint", DOCUMENT);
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
        Outcome outcome = run.perform("lint", DOCUMENT);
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
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Run 'adocent init'"));
    }
}
