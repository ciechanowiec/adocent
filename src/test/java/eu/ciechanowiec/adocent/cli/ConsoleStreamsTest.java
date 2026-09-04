package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/*
 * Which of the two streams coloring reaches. A diagnostic is read by a person, so it may carry
 * color, and command output is read by a program as readily as by a person, so it may not. The
 * decision arrives from outside rather than from the terminal this test happens to run in, which is
 * what lets both answers be observed on any machine.
 */
class ConsoleStreamsTest {

    private static final String ESCAPE = "\033[";

    private static final String DIAGNOSTIC = "The run did not finish";

    private static final String LINE = "[]";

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
     * The one property the JSON of a lint run depends on. Command output carries no escape sequence
     * whether coloring is on or off, so a run whose output is read by a program says the same thing
     * at a terminal that colors and at one that does not.
     */
    @Test
    void writesCommandOutputWithoutColorHoweverTheRunWasStarted() {
        Written colored = Written.colored();
        colored.streams().write(LINE);
        Written plain = Written.plain();
        plain.streams().write(LINE);
        assertEquals(plain.output(), colored.output());
        assertFalse(colored.output().contains(ESCAPE), colored.output());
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
