package eu.ciechanowiec.adocent.report;

import java.io.PrintWriter;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * The one line a spinner keeps redrawing.
 *
 * <p>The frame is read from how long the run has taken rather than counted, so nothing here is
 * assigned twice and a frame dropped by a slow terminal is skipped rather than repeated. The wait is
 * redrawn with the frame, because a spinner that turns without saying how long it has been turning
 * tells a reader only that the process is alive.
 *
 * @param target  where the line is drawn
 * @param label   what the run is doing
 * @param started the moment the run began
 * @param stopped what is counted down when the line is to stop being redrawn
 */
record SpinnerFrames(PrintWriter target, String label, Instant started, CountDownLatch stopped) {

    /**
     * How long one frame is shown, in milliseconds.
     */
    static final long FRAME_MILLIS = 80;

    /**
     * What returns the cursor to the start of the line and erases the whole of it.
     */
    static final String ERASED = "\r\033[2K";

    /*
     * A line is drawn only where the stream accepts color, which is the one condition a spinner is
     * started under, so the decoration it is drawn with is settled here rather than carried in.
     */
    private static final Decoration DECORATED = new Decoration(true);

    private static final String FRAMES = "⠋⠙⠹⠸⠼⠴⠦⠧⠇⠏";

    /**
     * Draws the line as it stands now.
     *
     * <p>The stream is written to through the field rather than through the accessor beside it,
     * because the accessor reads as a stream being opened here and the stream this draws on was
     * opened by the run and is closed by it.
     */
    void drawn() {
        Elapsed elapsed = Elapsed.since(this.started());
        this.target.print(
            "%s%s %s %s".formatted(
                ERASED, DECORATED.cyan(this.frame(elapsed)), this.label(),
                DECORATED.faint(elapsed.written())
            )
        );
        this.target.flush();
    }

    /**
     * Redraws the line until the run says to stop.
     *
     * <p>The wait between frames is also the wait for the run to end, so a run that ends between two
     * frames is not drawn over once more before the line is taken back.
     */
    void ticking() {
        try {
            while (!this.stopped().await(FRAME_MILLIS, TimeUnit.MILLISECONDS)) {
                this.drawn();
            }
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private String frame(Elapsed elapsed) {
        int shown = Math.toIntExact(elapsed.measured().toMillis() / FRAME_MILLIS % FRAMES.length());
        return FRAMES.substring(shown, shown + 1);
    }
}
