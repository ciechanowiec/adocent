package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AdocentTest {

    private static final String UNIMPLEMENTED = "is not implemented in this build";

    private static final String DOCUMENT = "README.adoc";

    private static final String HELP = "--help";

    @ParameterizedTest
    @ValueSource(
        strings = {"init", "lint", "convert", "rules", "rule", "rule api", "rule create", "version"}
    )
    void reportsUsageOfEveryPublicCommandWithoutRunningIt(String command, @TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(helpFor(command));
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertFalse(outcome.silentOnStandardOutput());
        assertFalse(outcome.output().contains(UNIMPLEMENTED));
    }

    @Test
    void reportsUsageOfAdocentItself(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(HELP);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains("convert"));
    }

    @Test
    void writesNothingToStandardOutputWhenTheRunDoesNotFinish(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("publish");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
    }

    @Test
    void writesExactlyOneDiagnosticWhenTheRunDoesNotFinish(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("publish");
        assertEquals(1, outcome.diagnosticLines());
    }

    @Test
    void refusesADocumentOutsideAnyGitRepository(@TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("does not belong to a Git repository"));
    }

    @Test
    void refusesADocumentOutsideTheProjectRepository(
        @TempDir Path workspace, @TempDir Path elsewhere
    ) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path outside = new CommandRun(elsewhere).document(DOCUMENT);
        Outcome outcome = run.perform("lint", outside.toString());
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
    }

    @Test
    @SneakyThrows
    void refusesADocumentReachedThroughASymbolicLink(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path real = Files.createDirectory(workspace.resolve("chapters"));
        Files.createSymbolicLink(workspace.resolve("link"), real);
        Outcome outcome = run.perform("lint", "link/%s".formatted(DOCUMENT));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Project path safety rejected"));
    }

    @Test
    @SneakyThrows
    void refusesAConvertInputReachedThroughASymbolicLink(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path real = Files.createDirectory(workspace.resolve("chapters"));
        Files.createSymbolicLink(workspace.resolve("link"), real);
        Outcome outcome = run.perform(
            "convert", "link/%s".formatted(DOCUMENT), "--to", "html"
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Project path safety rejected"));
    }

    @Test
    void treatsAnArgumentFileReferenceAsAnOrdinaryPath(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).initialized().perform("lint", "@arguments.adoc");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("@arguments.adoc"));
    }

    @Test
    void reportsTheFailureCodeThroughTheProcessStreams() {
        assertEquals(ExitCode.FAILED.code(), Adocent.exitCodeOf("publish"));
    }

    private static String[] helpFor(String command) {
        return Stream.concat(Arrays.stream(command.split(" ")), Stream.of(HELP))
            .toArray(String[]::new);
    }
}
