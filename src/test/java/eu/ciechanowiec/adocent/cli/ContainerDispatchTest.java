package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RecordingDocker;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * A host run is pointed at a real executable of the test's own in the place of the docker command,
 * so what that executable writes down is what really crossed the process boundary. Nothing here
 * needs a Docker daemon: the run that reads a carried reference and hands the command over is the
 * whole of what is under reading.
 */
class ContainerDispatchTest {

    private static final String IMAGE = "ghcr.io/ciechanowiec/adocent@sha256:" + "0123456789abcdef".repeat(4);

    /*
     * The reference a copy of adocent on the host carries. It is read from the test classpath rather
     * than from the resource the build writes, so what a host run does here is stated by the test.
     */
    private static final String HOST_REFERENCE = "/container/host-reference.txt";

    /*
     * The absent reference of the copy the runtime image carries, which is the copy that performs a
     * container command instead of handing it over.
     */
    private static final String NO_REFERENCE = "/container/no-such-reference.txt";

    private static final HostSystem MAC_OS = new HostSystem("Mac OS X");

    private static final String DOCUMENT = "README.adoc";

    private static final String MOUNTED_DOCUMENT = "/workspace/README.adoc";

    private static final int UNDEFINED_CODE = 7;

    /*
     * One finding, written the way the specification writes one, which is what the copy of adocent
     * inside the runtime image answers a lint run with.
     */
    private static final String FINDING = """
        {
          "document": "README.adoc",
          "language": "en",
          "rules": 94,
          "words": 12,
          "sentences": 2,
          "pages": 1,
          "findings": [
            {
              "path": "README.adoc",
              "line": 64,
              "column": 5,
              "rule": "Prose.Nonwords",
              "severity": "error",
              "message": "'irregardless' is not standard English"
            }
          ]
        }
        """;

    @Test
    void startsTheRuntimeImageForLintAndLintsNothingOnTheHost(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.LINT, DOCUMENT);
        assertEquals(
            crossing(workspace, CommandGrammar.LINT, MOUNTED_DOCUMENT, CommandGrammar.JSON_OPTION),
            docker.recorded()
        );
        assertTrue(outcome.silentOnStandardOutput(), outcome.output());
    }

    @Test
    void namesEveryRequestedFormatAsAnOptionOfTheContainerCommand(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, "pdf",
            CommandGrammar.FORMAT_OPTION, "html", CommandGrammar.FORMAT_OPTION, "pdf"
        );
        assertEquals(
            crossing(
                workspace, CommandGrammar.CONVERT, MOUNTED_DOCUMENT,
                CommandGrammar.FORMAT_OPTION, "html", CommandGrammar.FORMAT_OPTION, "pdf"
            ),
            docker.recorded()
        );
    }

    @Test
    void startsTheRuntimeImageForRulesWithNothingToName(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        hosted(workspace, docker).perform(CommandGrammar.RULES);
        assertEquals(
            crossing(workspace, CommandGrammar.RULES, CommandGrammar.JSON_OPTION), docker.recorded()
        );
    }

    /*
     * The container answers in JSON and the host draws the report, because the container has no
     * terminal, is told nothing about the one the run was started from, and could not decide anything
     * about it if it were.
     */
    @Test
    void drawsTheReportOnTheHostFromWhatTheContainerAnswered(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.answering(
            tools, ExitCode.ERROR_FINDINGS.code(), FINDING, ""
        );
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.LINT, DOCUMENT);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("64:5"), outcome.output());
        assertTrue(outcome.output().contains("Prose.Nonwords"), outcome.output());
        assertTrue(outcome.output().contains("1 finding in " + DOCUMENT), outcome.output());
    }

    @Test
    void passesOnWhatTheContainerAnsweredWhereTheAnswerIsWhatWasAskedFor(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.answering(
            tools, ExitCode.ERROR_FINDINGS.code(), FINDING, ""
        );
        Outcome outcome = hosted(workspace, docker)
            .perform(CommandGrammar.LINT, DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(FINDING.strip(), outcome.output().strip());
    }

    /*
     * A diagnostic written inside the image was written by the copy of adocent there, which already
     * said what stopped the run, so the host passes it on rather than restating it.
     */
    @Test
    void passesOnWhatTheContainerReportedAndShowsNoReportOverIt(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.answering(
            tools, ExitCode.FAILED.code(), "", "The file /workspace/README.adoc cannot be read"
        );
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput(), outcome.output());
        assertEquals(1, outcome.diagnosticLines(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("cannot be read"), outcome.diagnostics());
    }

    @ParameterizedTest
    @CsvSource({"0, COMPLETED", "1, ERROR_FINDINGS", "2, FAILED"})
    void answersWithTheExitCodeTheContainerReturned(
        int returned, ExitCode expected, @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, returned);
        assertEquals(expected, hosted(workspace, docker).perform(CommandGrammar.RULES).code());
    }

    @Test
    void answersWithTheFailureExitCodeWhenTheContainerReturnedACodeAdocentDoesNotDefine(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, UNDEFINED_CODE);
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.RULES);
        assertEquals(ExitCode.FAILED, outcome.code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"init", "completion"})
    void startsNoContainerForACommandThatBelongsOnTheHost(
        String command, @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        Outcome outcome = hosted(workspace, docker).perform(command);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
    }

    @Test
    void startsNoContainerForTheHelpOfAContainerCommand(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.LINT, "--help");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
    }

    /*
     * The root the person is standing in is read on the host, before the reference is, so a repository
     * adocent refuses costs no container start and answers with what is wrong with it rather than with
     * whatever the run inside the image would have found.
     */
    @Test
    @SneakyThrows
    void startsNoContainerForARepositoryRootAdocentRefuses(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun run = hosted(workspace, docker);
        Files.createDirectory(workspace.resolve(".vale"));
        Outcome outcome = run.perform(CommandGrammar.LINT, DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(".vale"), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
    }

    @Test
    void performsTheContainerCommandItselfWhenTheRunIsAlreadyInsideTheImage(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = new CommandRun(
            workspace, new ContainerBoundary(new RuntimeImageReference(NO_REFERENCE), docker.command(), MAC_OS)
        ).perform(CommandGrammar.RULES);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
        assertNotEquals("", outcome.output().strip());
    }

    /*
     * The repository the command works on, run by a copy of adocent that carries a runtime image
     * reference and therefore hands a container command over. The host system is pinned, because the
     * only thing it decides is whether the vector maps repository ownership.
     */
    private static CommandRun hosted(Path workspace, RecordingDocker docker) {
        CommandRun prepared = CommandRun.inRepositoryAt(workspace);
        prepared.document(DOCUMENT);
        return new CommandRun(
            workspace,
            new ContainerBoundary(new RuntimeImageReference(HOST_REFERENCE), docker.command(), MAC_OS)
        );
    }

    /*
     * The preflight the launcher makes first, then the whole container vector, then the command as
     * the copy of adocent inside the image receives it.
     */
    private static List<String> crossing(Path root, String... command) {
        return Stream.concat(
            Stream.of(
                "version", "--format", "{{.Server.Version}}",
                "run", "--rm", "--interactive",
                "--network", "none",
                "--cap-drop", "ALL",
                "--volume", root + ":/workspace:rw",
                "--workdir", "/workspace",
                IMAGE
            ),
            Stream.of(command)
        ).toList();
    }
}
