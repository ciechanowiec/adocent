package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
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

    private static final String DOCUMENT = "README.adoc";

    private static final String HELP = "--help";

    private static final String NO_REFERENCE = "/container/no-such-reference.txt";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "init", "lint", "convert", "rules", "rule", "rule api", "rule create", "version",
            "completion"
        }
    )
    void reportsUsageOfEveryPublicCommandWithoutRunningIt(String command, @TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(helpFor(command));
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertFalse(outcome.silentOnStandardOutput());
        assertTrue(outcome.output().contains("Usage: adocent %s".formatted(command)));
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

    /*
     * An argument vector the grammar refused is answered with the command whose usage states the
     * accepted form. The command named is the one the parser was reading when it refused, so a
     * refusal inside a subcommand sends the reader to that subcommand rather than to the root.
     */
    @Test
    void namesTheCommandWhoseUsageStatesTheFormThatWasRefused(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("convert", DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains("Run 'adocent convert --help'"), outcome.diagnostics());
    }

    @Test
    void namesTheAcceptedCommandsWhenTheArgumentVectorNamesNone(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform();
        assertEquals(ExitCode.FAILED, outcome.code());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains("Run 'adocent --help'"), outcome.diagnostics());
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

    /*
     * A run can be stopped by something no command declares: a class whose static initializer throws,
     * a library raising an unchecked exception of its own, a custom rule answering with something that
     * is not what it says it is. The exit code the operating system sees has to mean the same thing
     * then as it does for a failure adocent states itself, because a caller reading it cannot tell the
     * two apart and the specification gives 1 to a lint that found errors.
     *
     * What raises the failure matters less than where: past every catch a command states, on the
     * ordinary path of a run that was going to complete. A stream that cannot be written to raises one
     * there, in the line a command writes rather than in anything a command checks first.
     */
    @Test
    void endsWithTheFailureCodeWhenSomethingNoCommandDeclaresStopsTheRun(@TempDir Path workspace) {
        Outcome outcome = stoppedBy(workspace, new IllegalStateException("The stream failed"));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().startsWith("The run did not finish: "), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("The stream failed"), outcome.diagnostics());
    }

    /*
     * A throwable of this kind is usually a wrapper, and the wrapper is the half that says nothing: a
     * class whose static initializer throws arrives as an ExceptionInInitializerError carrying no
     * message at all, and what happened is recorded only underneath it. A diagnostic naming the
     * wrapper would tell an author that the run did not finish and nothing more.
     */
    @Test
    void namesWhatStoppedTheRunRatherThanTheWrapperItArrivedIn(@TempDir Path workspace) {
        Outcome outcome = stoppedBy(
            workspace, new IllegalStateException("The wrapper", new ArithmeticException("The cause"))
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().contains("The cause"), outcome.diagnostics());
        assertFalse(outcome.diagnostics().contains("The wrapper"), outcome.diagnostics());
    }

    /*
     * A cause chain is a chain only by convention, and nothing stops a throwable from being reached
     * again further down the chain that starts at it. Walking such a chain to its end never ends, and
     * a run stopped by one still owes its caller an exit code and one diagnostic.
     */
    @Test
    void writesOneDiagnosticWhenTheCauseChainLoopsBackOnItself(@TempDir Path workspace) {
        Outcome outcome = stoppedBy(
            workspace, new IllegalStateException("The failure that loops", new LoopingException())
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertEquals(1, outcome.diagnosticLines());
        assertTrue(outcome.diagnostics().startsWith("The run did not finish: "), outcome.diagnostics());
    }

    /*
     * A run whose standard output cannot be written to, performing a command that writes to it. What
     * the run produced is nowhere to be read, so the outcome carries the diagnostics alone.
     */
    private static Outcome stoppedBy(Path workspace, IllegalStateException failure) {
        ByteArrayOutputStream reported = new ByteArrayOutputStream();
        ExitCode code = new Adocent(
            new ConsoleStreams(
                new PrintStream(new BrokenStream(failure), true, StandardCharsets.UTF_8),
                new PrintStream(reported, true, StandardCharsets.UTF_8),
                false
            ),
            workspace,
            new ContainerBoundary(new RuntimeImageReference(NO_REFERENCE))
        ).execute("version");
        return new Outcome(code, "", reported.toString(StandardCharsets.UTF_8));
    }

    private static String[] helpFor(String command) {
        return Stream.concat(Arrays.stream(command.split(" ")), Stream.of(HELP))
            .toArray(String[]::new);
    }

    /*
     * Every write to this stream fails, which is what a command has no reason to expect and therefore
     * no reason to catch.
     */
    private static final class BrokenStream extends OutputStream {

        private final IllegalStateException failure;

        private BrokenStream(IllegalStateException failure) {
            this.failure = failure;
        }

        @Override
        public void write(int datum) {
            throw this.failure;
        }
    }

    /*
     * A failure that is its own cause, which is the shortest chain that loops back on itself. A cause
     * chain is a chain only by convention: what a cause is, is whatever getCause answers with, and
     * nothing about it promises that walking it ever reaches an end.
     */
    private static final class LoopingException extends RuntimeException {

        private LoopingException() {
            super("The failure that is its own cause");
        }

        @Override
        public Throwable getCause() {
            return this;
        }
    }
}
