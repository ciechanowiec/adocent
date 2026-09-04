package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;
import picocli.CommandLine.ParseResult;

/*
 * The options a reader of any command-line tool writes without being told they exist. What each one
 * of these reads for is that the short form and the long form are the same option rather than two
 * that happen to agree today, which is why the answer of the short form is compared against the
 * answer of the long form rather than against a written-out expectation of its own.
 */
class ConventionalOptionsTest {

    private static final String DOCUMENT = "README.adoc";

    @Test
    void answersTheShortFormOfHelpWithWhatTheLongFormAnswers(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Outcome shorthand = run.perform("-h");
        assertEquals(ExitCode.COMPLETED, shorthand.code());
        assertEquals(run.perform("--help").output(), shorthand.output());
        assertTrue(shorthand.output().contains("Usage: adocent"), shorthand.output());
    }

    @Test
    void answersTheShortFormOfTheVersionOptionWithWhatTheLongFormAnswers(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Outcome shorthand = run.perform("-V");
        assertEquals(ExitCode.COMPLETED, shorthand.code());
        assertEquals(run.perform("--version").output(), shorthand.output());
        assertFalse(shorthand.silentOnStandardOutput());
    }

    /*
     * The option and the command answer the same question, so they are read against each other. A
     * copy of adocent that names a runtime image writes two lines and one that names none writes
     * one, and neither of those is written out here, because which of them this build produces is
     * not what this is about.
     */
    @Test
    void writesTheSameVersionThroughTheOptionAsThroughTheCommand(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        assertEquals(run.perform("version").output(), run.perform("--version").output());
    }

    /*
     * The version option answers for the copy of adocent that was run. A public command is not a
     * copy of adocent, so the option belongs to the root alone and a command carrying it is refused
     * the way any other option that command does not declare is refused.
     */
    @Test
    void refusesTheVersionOptionOnAPublicCommand(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("rules", "--version");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
    }

    @Test
    void readsTheShortFormOfTheOutputFormatAsTheLongFormIsRead(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path document = run.document(DOCUMENT);
        assertEquals(
            "convert %s to pdf".formatted(document),
            described(run, "convert", DOCUMENT, "-t", "pdf")
        );
    }

    @Test
    void collapsesTheShortFormAndTheLongFormOfOneOutputFormatToOne(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path document = run.document(DOCUMENT);
        assertEquals(
            "convert %s to pdf".formatted(document),
            described(run, "convert", DOCUMENT, "-t", "pdf", "--to", "pdf")
        );
    }

    /*
     * A usage message closes with one example of the command it belongs to, so that a reader who
     * asked what a command takes is shown it taken rather than only described.
     */
    @Test
    void closesTheUsageOfACommandWithAWorkedExample(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("convert", "--help");
        assertTrue(outcome.output().contains("Example:"), outcome.output());
        assertTrue(outcome.output().contains("adocent convert README.adoc"), outcome.output());
    }

    private static String described(CommandRun run, String... arguments) {
        ParseResult parsed = new CommandLine(new CommandGrammar().specification())
            .parseArgs(arguments);
        return new Invocation(run.workingDirectory()).of(parsed).description();
    }
}
