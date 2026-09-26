package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What a person who typed no option is shown after a lint run. The answer of the run is the JSON every
 * other reading of a lint asks for, and this is the one rendering of it a reader meets by default.
 */
class LintReportTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String ESCAPE = "\033[";

    @Test
    void writesAReportRatherThanTheAnswerWhenNoOptionAsksForTheAnswer(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains(DOCUMENT), outcome.output());
        assertTrue(outcome.output().contains("3:12"), outcome.output());
        assertTrue(outcome.output().contains("English.Contractions"), outcome.output());
        assertTrue(outcome.output().contains("'is not' writes out in full"), outcome.output());
        assertTrue(outcome.output().contains("1 finding in " + DOCUMENT), outcome.output());
        assertTrue(outcome.output().contains("Lint took"), outcome.output());
    }

    @Test
    void writesAReportSayingSoWhenARunFoundNothing(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.document(DOCUMENT, "= Title\n\nThe client asked for a report.\n");
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains("No findings in " + DOCUMENT), outcome.output());
    }

    /*
     * The report of a run whose output was redirected somewhere carries the words alone, so a reader
     * of the file it went to has nothing to strip.
     */
    @Test
    void writesAReportWithoutAnEscapeSequenceWhereTheStreamTakesNoColor(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        assertFalse(run.perform("lint", DOCUMENT).output().contains(ESCAPE));
    }
}
