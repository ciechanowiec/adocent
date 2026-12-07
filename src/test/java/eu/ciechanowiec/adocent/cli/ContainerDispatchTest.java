package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RecordingDocker;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import java.nio.charset.StandardCharsets;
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
 *
 * A conversion that includes DOCX is the one command handed over, because it finishes with Pandoc,
 * which only the image installs. Every other command, an HTML or PDF conversion among them, is
 * performed by the run on the host, which carries what it needs.
 */
class ContainerDispatchTest {

    private static final String IMAGE = "ghcr.io/ciechanowiec/adocent@sha256:" + "0123456789abcdef".repeat(4);

    /*
     * The reference a copy of adocent on the host carries. It is read from the test classpath rather
     * than from the resource the build writes, so what a host run does here is stated by the test.
     */
    private static final String HOST_REFERENCE = "/container/host-reference.txt";

    private static final HostSystem MAC_OS = new HostSystem("Mac OS X");

    private static final String DOCUMENT = "README.adoc";

    private static final String MOUNTED_DOCUMENT = "/workspace/README.adoc";

    private static final String HTML = "html";

    private static final String PDF = "pdf";

    private static final String DOCX = "docx";

    private static final int UNDEFINED_CODE = 7;

    @Test
    void startsTheRuntimeImageForADocxConversion(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        hosted(workspace, docker).perform(CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX);
        assertEquals(
            crossing(workspace, CommandGrammar.CONVERT, MOUNTED_DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX),
            docker.recorded()
        );
    }

    /*
     * A request naming DOCX beside other formats crosses whole, so the run inside the image produces
     * every format of it, in one order whatever order they were named in.
     */
    @Test
    void handsEveryRequestedFormatOverWhenDocxIsAmongThem(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, PDF,
            CommandGrammar.FORMAT_OPTION, HTML, CommandGrammar.FORMAT_OPTION, PDF,
            CommandGrammar.FORMAT_OPTION, DOCX
        );
        assertEquals(
            crossing(
                workspace, CommandGrammar.CONVERT, MOUNTED_DOCUMENT,
                CommandGrammar.FORMAT_OPTION, DOCX, CommandGrammar.FORMAT_OPTION, HTML,
                CommandGrammar.FORMAT_OPTION, PDF
            ),
            docker.recorded()
        );
    }

    /*
     * The container writes the outputs beside the document and the host draws the report of them,
     * because the container has no terminal, is told nothing about the one the run was started from,
     * and could not decide anything about it if it were.
     */
    @Test
    @SneakyThrows
    void drawsTheReportOnTheHostFromWhatTheContainerWrote(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        CommandRun run = hosted(workspace, docker);
        Files.writeString(workspace.resolve("README.docx"), "written inside the image");
        Outcome outcome = run.perform(CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("README.docx"), outcome.output());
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
        Outcome outcome = hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX
        );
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
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX
        );
        assertEquals(expected, outcome.code(), outcome.diagnostics());
    }

    @Test
    void answersWithTheFailureExitCodeWhenTheContainerReturnedACodeAdocentDoesNotDefine(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, UNDEFINED_CODE);
        Outcome outcome = hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX
        );
        assertEquals(ExitCode.FAILED, outcome.code());
    }

    /*
     * HTML and PDF are produced by libraries the JAR carries, so a conversion to either is performed
     * where it was asked for, by a run that could have started the image, and its report is drawn from
     * the files it wrote.
     */
    @Test
    @SneakyThrows
    void convertsToHtmlAndPdfOnTheHostWithoutStartingTheImage(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, HTML, CommandGrammar.FORMAT_OPTION, PDF
        );
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
        String html = Files.readString(workspace.resolve("README.html"));
        assertTrue(html.contains("<html"), html);
        byte[] pdf = Files.readAllBytes(workspace.resolve("README.pdf"));
        assertEquals("%PDF-1.5", new String(pdf, 0, "%PDF-1.5".length(), StandardCharsets.ISO_8859_1));
        assertTrue(outcome.output().contains("README.html"), outcome.output());
        assertTrue(outcome.output().contains("README.pdf"), outcome.output());
    }

    /*
     * A person watching a conversion performed on the host is shown what it waits on, as a person
     * watching one the runtime image performs is. The line is taken back before the report is written.
     */
    @Test
    void drawsWhatAHostConversionIsDoingAndTakesItBackBeforeTheReport(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = hosted(workspace, docker).performWatched(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, HTML
        );
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("Converting README.adoc into html"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().endsWith("\r\033[2K"), outcome.diagnostics());
        assertTrue(outcome.output().contains("README.html"), outcome.output());
        assertEquals(List.of(), docker.recorded());
    }

    @ParameterizedTest
    @ValueSource(strings = {HTML, PDF})
    @SneakyThrows
    void convertsToEitherFormatAloneWithoutStartingTheImage(
        String format, @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = hosted(workspace, docker).perform(
            CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, format
        );
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
        assertTrue(Files.size(workspace.resolve("README." + format)) > 0);
    }

    /*
     * The JAR carries every library and model a lint reaches, so the lint is performed where it was
     * asked for, by a run that could have started the image.
     */
    @Test
    void lintsOnTheHostWithoutStartingTheImage(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.LINT, DOCUMENT, CommandGrammar.JSON_OPTION);
        assertNotEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("\"findings\""), outcome.output());
        assertEquals(List.of(), docker.recorded());
    }

    @Test
    void listsTheRulesOnTheHostWithoutStartingTheImage(@TempDir Path workspace, @TempDir Path tools) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.RULES, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Prose.Nonwords"), outcome.output());
        assertEquals(List.of(), docker.recorded());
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
        Outcome outcome = hosted(workspace, docker).perform(CommandGrammar.CONVERT, "--help");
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
        Outcome outcome = run.perform(CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX);
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(".vale"), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
    }

    @Test
    @SneakyThrows
    void performsTheContainerCommandItselfWhenTheRunIsAlreadyInsideTheImage(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        RecordingDocker docker = RecordingDocker.serving(tools, ExitCode.COMPLETED.code());
        CommandRun.inRepositoryAt(workspace).initialized().document(DOCUMENT);
        Outcome outcome = new CommandRun(
            workspace, new ContainerBoundary(CommandRun.IN_IMAGE.reference(), docker.command(), MAC_OS)
        ).perform(CommandGrammar.CONVERT, DOCUMENT, CommandGrammar.FORMAT_OPTION, DOCX);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(List.of(), docker.recorded());
        assertTrue(Files.size(workspace.resolve("README.docx")) > 0);
    }

    /*
     * The repository the command works on, run by a copy of adocent that carries a runtime image
     * reference and therefore hands a DOCX conversion over. The host system is pinned, because the only
     * thing it decides is whether the vector maps repository ownership.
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
                "--mount", "type=bind,\"source=" + root + "\",target=/workspace",
                "--workdir", "/workspace",
                IMAGE
            ),
            Stream.of(command)
        ).toList();
    }
}
