package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * An invocation inside the closed grammar is observed by it reaching what lies behind the parser: a
 * command that is implemented performs its work, and one that is not is refused by name and with its
 * arguments resolved. An invocation outside the grammar reaches neither, which tells the two apart.
 */
class CommandGrammarTest {

    private static final String UNIMPLEMENTED = "is not implemented in this build";

    private static final String DOCUMENT = "README.adoc";

    @Test
    void acceptsTheInitializationCommand(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("init");
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertFalse(outcome.silentOnStandardOutput());
    }

    @Test
    void acceptsTheLintCommandWithOneDocumentPath(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.withoutFragmentRules();
        run.document(DOCUMENT);
        assertPerformed(run.perform("lint", DOCUMENT));
    }

    @Test
    void acceptsTheConvertCommandWithEveryOutputFormat(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path document = run.document(DOCUMENT);
        Outcome outcome = run.perform(
            "convert", DOCUMENT, "--to", "pdf", "--to", "html", "--to", "docx"
        );
        assertAccepted(outcome, "convert %s to docx, html, pdf".formatted(document));
    }

    @Test
    void collapsesARepeatedOutputFormatToOne(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Path document = run.document(DOCUMENT);
        Outcome outcome = run.perform(
            "convert", DOCUMENT, "--to", "pdf", "--to", "pdf"
        );
        assertAccepted(outcome, "convert %s to pdf".formatted(document));
    }

    @Test
    void acceptsTheRegistryQueryCommand(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        assertPerformed(run.perform("rules"));
    }

    @Test
    void acceptsTheRuleApiCommand(@TempDir Path workspace) {
        assertPerformed(CommandRun.inRepositoryAt(workspace).perform("rule", "api"));
    }

    @Test
    void acceptsTheRuleCreationCommand(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        assertPerformed(run.perform("rule", "create", "NoShouting"));
    }

    @Test
    void acceptsTheVersionCommand(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("version");
        assertAccepted(outcome, "version");
    }

    @Test
    void rejectsACommandOutsideTheClosedSet(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("publish");
        assertRejected(outcome);
    }

    @Test
    void rejectsAnInvocationNamingNoCommand(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform();
        assertRejected(outcome);
    }

    @Test
    void rejectsRuleAuthoringWithoutASubcommand(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("rule");
        assertRejected(outcome);
    }

    @Test
    void rejectsLintWithoutADocumentPath(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("lint");
        assertRejected(outcome);
    }

    @Test
    void rejectsLintWithMoreThanOneDocumentPath(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("lint", DOCUMENT, "OTHER.adoc");
        assertRejected(outcome);
    }

    @Test
    void rejectsConvertWithoutTheRequiredFormatOption(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("convert", DOCUMENT);
        assertRejected(outcome);
    }

    @Test
    void rejectsAnOutputFormatOutsideTheThreeAccepted(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("convert", DOCUMENT, "--to", "epub");
        assertRejected(outcome);
        assertTrue(outcome.diagnostics().contains("epub"));
    }

    @Test
    void rejectsAnOptionTheGrammarDoesNotDeclare(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("rules", "--verbose");
        assertRejected(outcome);
    }

    @Test
    void rejectsTheVersionOptionBecauseVersionIsACommand(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("--version");
        assertRejected(outcome);
    }

    private static void assertPerformed(Outcome outcome) {
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertFalse(outcome.silentOnStandardOutput());
    }

    private static void assertAccepted(Outcome outcome, String description) {
        assertEquals(ExitCode.FAILED, outcome.code());
        assertEquals(
            "%s %s".formatted(description, UNIMPLEMENTED),
            outcome.diagnostics().strip()
        );
    }

    private static void assertRejected(Outcome outcome) {
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput());
        assertFalse(outcome.diagnostics().contains(UNIMPLEMENTED));
    }
}
