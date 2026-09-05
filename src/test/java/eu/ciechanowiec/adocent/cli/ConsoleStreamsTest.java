package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import picocli.CommandLine.Help.Ansi;

/*
 * How each of the two streams is written, and what a run draws while it works. The decision arrives
 * from outside rather than from the terminal this test happens to run in, which is what lets every
 * answer be observed on any machine.
 */
class ConsoleStreamsTest {

    private static final String ESCAPE = "\033[";

    private static final String DIAGNOSTIC = "The run did not finish";

    private static final String LINE = "[]";

    private static final String LABEL = "Linting README.adoc";

    private static final String MARK = "✖";

    @Test
    void writesAColoredDiagnosticThatStillCarriesTheSentenceItWasGiven() {
        Written written = Written.colored();
        written.streams().report(DIAGNOSTIC);
        assertTrue(written.diagnostics().contains(ESCAPE), written.diagnostics());
        assertTrue(written.diagnostics().contains(DIAGNOSTIC), written.diagnostics());
    }

    @Test
    void writesAPlainDiagnosticWhenColoringIsOff() {
        Written written = Written.plain();
        written.streams().report(DIAGNOSTIC);
        assertEquals(DIAGNOSTIC + System.lineSeparator(), written.diagnostics());
    }

    /*
     * The one property the JSON of a lint run depends on. What is handed to this stream is written
     * exactly as it was handed over, so a command answering with JSON says the same thing at a
     * terminal that colors and at one that does not. What decides whether a report carries color is
     * the decoration a command draws it with, which is asked for separately.
     */
    @Test
    void writesWhatItWasHandedWithoutAddingAnythingToIt() {
        Written colored = Written.colored();
        colored.streams().write(LINE);
        Written plain = Written.plain();
        plain.streams().write(LINE);
        assertEquals(plain.output(), colored.output());
        assertFalse(colored.output().contains(ESCAPE), colored.output());
    }

    @Test
    void answersForWhatTheStreamACommandProducesOnAccepts() {
        assertTrue(Written.colored().streams().decoration().applied());
        assertFalse(Written.plain().streams().decoration().applied());
    }

    /*
     * A run whose diagnostics were redirected somewhere draws nothing, because a turning line is
     * drawn by erasing the line before it and a file keeps every frame it was given.
     */
    @Test
    void drawsNoProgressWhereNobodyIsWatching() {
        Written written = Written.plain();
        written.streams().progress(LABEL).close();
        assertEquals("", written.diagnostics());
        assertEquals("", written.output());
    }

    @Test
    void drawsWhatTheRunIsDoingWhereSomebodyIsWatching() {
        Written written = Written.colored();
        written.streams().progress(LABEL).close();
        assertTrue(written.diagnostics().contains(LABEL), written.diagnostics());
        assertEquals("", written.output());
    }

    /*
     * The usage message is colored on the answer the run reached about its own streams rather than on
     * the one the parsing library would read for itself, so a usage message and a report written by
     * the same run agree about the terminal they reached.
     */
    @Test
    void colorsTheUsageMessageOnTheSameAnswerAsEverythingElse() {
        assertEquals(Ansi.ON, Written.colored().streams().ansi());
        assertEquals(Ansi.OFF, Written.plain().streams().ansi());
    }

    @Test
    void marksADiagnosticOnlyWhereTheStreamTakesASymbol() {
        Written colored = Written.colored();
        colored.streams().report(DIAGNOSTIC);
        assertTrue(colored.diagnostics().contains(MARK), colored.diagnostics());
        Written plain = Written.plain();
        plain.streams().report(DIAGNOSTIC);
        assertEquals(DIAGNOSTIC + System.lineSeparator(), plain.diagnostics());
    }

    @Test
    void keepsWhatACommandProducesApartFromWhatStoppedTheRun() {
        Written written = Written.colored();
        written.streams().write(LINE);
        written.streams().report(DIAGNOSTIC);
        assertFalse(written.output().contains(DIAGNOSTIC), written.output());
        assertFalse(written.diagnostics().contains(LINE), written.diagnostics());
    }

    /*
     * The streams of one run, held beside the buffers they were built over, so that what a test
     * observes is what a reader of that run would have seen.
     */
    private record Written(
        ConsoleStreams streams, ByteArrayOutputStream produced, ByteArrayOutputStream reported
    ) {

        private static Written colored() {
            return of(true);
        }

        private static Written plain() {
            return of(false);
        }

        private static Written of(boolean colored) {
            ByteArrayOutputStream produced = new ByteArrayOutputStream();
            ByteArrayOutputStream reported = new ByteArrayOutputStream();
            return new Written(
                new ConsoleStreams(
                    new PrintStream(produced, true, StandardCharsets.UTF_8),
                    new PrintStream(reported, true, StandardCharsets.UTF_8),
                    colored
                ),
                produced,
                reported
            );
        }

        private String output() {
            return this.produced().toString(StandardCharsets.UTF_8);
        }

        private String diagnostics() {
            return this.reported().toString(StandardCharsets.UTF_8);
        }
    }
}
