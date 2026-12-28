package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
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

    private static final String ERASED = "\r\033[2K";

    private static final String LABEL = "Linting " + DOCUMENT;

    @Test
    void writesAReportRatherThanTheAnswerWhenNoOptionAsksForTheAnswer(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains(DOCUMENT), outcome.output());
        assertTrue(outcome.output().contains("3:12"), outcome.output());
        assertTrue(outcome.output().contains("English.Contractions"), outcome.output());
        assertTrue(outcome.output().contains("'is not' writes out in full"), outcome.output());
        assertTrue(outcome.output().contains("1 finding in " + DOCUMENT), outcome.output());
        assertTrue(outcome.output().contains("Lint took"), outcome.output());
        assertTrue(outcome.output().contains("a finding can be a false positive"), outcome.output());
    }

    @Test
    void writesAReportSayingSoWhenARunFoundNothing(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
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
        CommandRun run = ProseProject.prepared(workspace);
        assertFalse(run.perform("lint", DOCUMENT).output().contains(ESCAPE));
    }

    /*
     * A person watching a lint is shown what it waits on. The line is taken back before the report is
     * written, so the report carries none of it.
     */
    @Test
    void drawsWhatTheRunIsDoingAndTakesItBackBeforeTheReport(@TempDir Path workspace) {
        Outcome outcome = ProseProject.prepared(workspace).performWatched("lint", DOCUMENT);
        assertTrue(outcome.diagnostics().contains(LABEL), outcome.diagnostics());
        assertTrue(outcome.diagnostics().endsWith(ERASED), outcome.diagnostics());
        assertFalse(outcome.output().contains(LABEL), outcome.output());
        assertTrue(outcome.output().contains("1 finding in " + DOCUMENT), outcome.output());
    }

    /*
     * The machine answer of a watched run is the answer of an unwatched one, because the progress is
     * drawn on the stream that carries no answer.
     */
    @Test
    void keepsTheProgressOffTheAnswer(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        Outcome watched = run.performWatched("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertTrue(watched.diagnostics().contains(LABEL), watched.diagnostics());
        assertEquals(run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION).output(), watched.output());
    }
}
