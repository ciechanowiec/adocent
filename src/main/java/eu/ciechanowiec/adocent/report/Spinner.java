package eu.ciechanowiec.adocent.report;

import java.io.PrintWriter;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;

/**
 * The progress of a run, drawn as one turning line that is taken back when the run ends.
 *
 * <p>The first frame is drawn by the thread that starts the spinner, so a run says what it is doing
 * before anything else can happen, and every frame after it is drawn by a thread of its own. The
 * cursor is never hidden. A run stopped by a signal never reaches the taking back of the line, and a
 * hidden cursor would outlive the process that hid it, which is a worse thing to leave behind than one
 * unfinished line.
 *
 * @param target  where the line is drawn
 * @param stopped what is counted down to stop the drawing
 * @param ticker  the thread drawing every frame after the first
 */
record Spinner(PrintWriter target, CountDownLatch stopped, Thread ticker) implements Progress {

    private static final String NAME = "adocent-progress";

    /**
     * Starts drawing on the given stream.
     *
     * @param target where the line is drawn
     * @param label  what the run is doing
     * @return the spinner being drawn
     */
    static Progress started(PrintWriter target, String label) {
        CountDownLatch stopped = new CountDownLatch(1);
        SpinnerFrames frames = new SpinnerFrames(target, label, Instant.now(), stopped);
        frames.drawn();
        return new Spinner(
            target, stopped, Thread.ofVirtual().name(NAME).start(frames::ticking)
        );
    }

    /*
     * The drawing is stopped and waited for before the line is taken back, because a frame still on
     * its way to the stream would be drawn over an erased line and stay there.
     *
     * A wait that is interrupted stops waiting and erases anyway. The interruption is handed back to
     * the thread that carries it, and the one thing this method owes the person either way is a line
     * they can read the report on.
     */
    @Override
    public void close() {
        this.stopped().countDown();
        try {
            this.ticker().join();
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
        this.target().print(SpinnerFrames.ERASED);
        this.target().flush();
    }
}
