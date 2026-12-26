package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/*
 * What a run shows while a command it cannot hurry is running. The stream is a buffer of the test's
 * own, so every frame that would have reached a terminal is read back here instead.
 */
class SpinnerTest {

    private static final String LABEL = "Linting README.adoc";

    private static final String ERASED = "\r\033[2K";

    private static final String HIDDEN_CURSOR = "\033[?25l";

    /*
     * More frames than the one the starting thread draws, so that a line still turning is told from a
     * line drawn once and left alone.
     */
    private static final int MORE_THAN_THE_FIRST = 3;

    @Test
    void saysWhatTheRunIsDoingBeforeAnythingElseCanHappen() {
        Written written = new Written();
        written.progress().close();
        assertTrue(written.text().contains(LABEL), written.text());
    }

    @Test
    void takesBackTheLineItDrewWhenTheRunEnds() {
        Written written = new Written();
        written.progress().close();
        assertTrue(written.text().endsWith(ERASED), written.text());
    }

    /*
     * The line keeps turning while the run does, and says how long it has been turning. A spinner that
     * stopped after its first frame would tell a reader only that a process once started. The wait is
     * on the frames themselves rather than on a stretch of time, so a slow machine draws them late
     * rather than failing.
     */
    @Test
    void keepsRedrawingTheLineWhileTheRunGoesOn() {
        Written written = new Written();
        try (Progress _ = written.progress()) {
            while (drawings(written.text()) <= MORE_THAN_THE_FIRST) {
                Thread.onSpinWait();
            }
        }
        assertTrue(drawings(written.text()) > MORE_THAN_THE_FIRST, written.text());
        assertTrue(written.text().contains("0."), written.text());
    }

    @Test
    void writesNothingAtAllWhereNobodyIsWatching() {
        Written written = new Written();
        Progress.hidden().close();
        assertEquals("", written.text());
    }

    /*
     * The cursor is never hidden. A run stopped by a signal never reaches the taking back of the line,
     * and a hidden cursor would outlive the process that hid it.
     */
    @Test
    void hidesNoCursorItCouldNotBringBack() {
        Written written = new Written();
        written.progress().close();
        assertFalse(written.text().contains(HIDDEN_CURSOR), written.text());
    }

    private static int drawings(String text) {
        return (text.length() - text.replace(ERASED, "").length()) / ERASED.length();
    }

    /*
     * The buffer a run would have drawn on, held beside the writer built over it.
     */
    private static final class Written {

        private final ByteArrayOutputStream drawn;

        private final PrintWriter target;

        private Written() {
            this.drawn = new ByteArrayOutputStream();
            this.target = new PrintWriter(
                new OutputStreamWriter(this.drawn, StandardCharsets.UTF_8), true
            );
        }

        private Progress progress() {
            return Progress.shown(this.target, LABEL);
        }

        private String text() {
            this.target.flush();
            return this.drawn.toString(StandardCharsets.UTF_8);
        }
    }
}
