package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.DockerCommand;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.UsageManual;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import picocli.CommandLine;
import picocli.CommandLine.ParseResult;

class UsageCommandTest {

    private static final String COMMAND = "usage";

    @Test
    void readsTheInvocationAsAHostDocumentationRequest(@TempDir Path workspace) {
        ParseResult parsed = new CommandLine(new CommandGrammar().specification()).parseArgs(COMMAND);
        CommandRequest request = new Invocation(workspace).of(parsed);
        assertEquals(COMMAND, request.description());
        assertTrue(request.label().contains("manual"), request.label());
        assertTrue(request.containerCommand().isEmpty());
        assertFalse(request.worksOnProjectRepository());
    }

    @Test
    @SneakyThrows
    void writesTheWholeManualWithoutCreatingAProjectOrStartingDocker(@TempDir Path workspace) {
        ContainerBoundary boundary = new ContainerBoundary(
            new RuntimeImageReference("/container/host-reference.txt"),
            new DockerCommand(workspace.resolve("absent-docker").toString()), new HostSystem("Linux")
        );
        Outcome outcome = new CommandRun(workspace, boundary).perform(COMMAND);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(new UsageManual().text() + System.lineSeparator(), outcome.output());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
        try (Stream<Path> contents = Files.list(workspace)) {
            assertEquals(0L, contents.count());
        }
    }

    @Test
    void ignoresInvalidConfigurationAndLocalDocumentation(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.configured("guidelines: [unknown]\nrules: [\n");
        run.document("README.adoc", "A local document, not the product manual.\n");
        run.document("src/main/resources/reference/commands.json", "Local content\n");
        Outcome outcome = run.perform(COMMAND);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(new UsageManual().text() + System.lineSeparator(), outcome.output());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-h", "--help"})
    void explainsItsSyntaxWithoutPrintingTheManual(String option, @TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(COMMAND, option);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Usage: adocent usage"), outcome.output());
        assertFalse(outcome.output().contains("[[abstract]]"), outcome.output());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"README.adoc", "--full", "--json", "--to", "--section", "--version"})
    void rejectsArgumentsOutsideItsGrammar(String argument, @TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(COMMAND, argument);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertTrue(outcome.diagnostics().contains("adocent usage --help"), outcome.diagnostics());
    }

    @Test
    void listsTheCommandInRootHelpAndTheMissingCommandDiagnostic(@TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        assertTrue(run.perform("--help").output().contains("  usage "));
        assertTrue(run.perform().diagnostics().contains("usage"));
    }

    @Test
    void keepsTheManualAndDiagnosticsUndecoratedOnATerminal(@TempDir Path workspace) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream diagnostics = new ByteArrayOutputStream();
        ConsoleStreams streams = new ConsoleStreams(
            new PrintStream(output, true, StandardCharsets.UTF_8),
            new PrintStream(diagnostics, true, StandardCharsets.UTF_8), true
        );
        ExitCode code = new Adocent(streams, workspace, new ContainerBoundary(), IsolatedAccount.configured())
            .execute(COMMAND);
        assertEquals(ExitCode.COMPLETED, code);
        assertEquals(new UsageManual().text() + System.lineSeparator(), output.toString(StandardCharsets.UTF_8));
        assertEquals("", diagnostics.toString(StandardCharsets.UTF_8));
    }
}
