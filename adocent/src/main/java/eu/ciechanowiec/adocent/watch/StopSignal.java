package eu.ciechanowiec.adocent.watch;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The signals that end one run: the request to stop, the close that follows it, and the moment
 * everything the run opened is closed.
 *
 * <p>A run is asked to stop from another thread, usually the one the process runs its shutdown on,
 * and that thread waits until the run has closed what it opened, because the process ends as soon as
 * it stops waiting.
 *
 * @param since    when the run started
 * @param stopping counted down when the run is asked to stop
 * @param closing  set by whichever path closes the run first
 * @param finished counted down once the run has closed everything it opened
 */
record StopSignal(Instant since, CountDownLatch stopping, AtomicBoolean closing, CountDownLatch finished) {

    /**
     * Signals of a run starting now.
     */
    StopSignal() {
        this(Instant.now(), new CountDownLatch(1), new AtomicBoolean(), new CountDownLatch(1));
    }

    /**
     * Asks the run to stop.
     */
    void requested() {
        this.stopping().countDown();
    }

    /**
     * Waits for a request to stop.
     *
     * @param patience how long to wait
     * @return whether the run was asked to stop, which an interrupted wait counts as
     */
    boolean awaited(Duration patience) {
        return waited(this.stopping(), patience);
    }

    /**
     * Claims the closing of the run, which only one path may do.
     *
     * @return whether this call claimed it
     */
    boolean claimed() {
        return this.closing().compareAndSet(false, true);
    }

    /**
     * Records that the run closed everything it opened.
     */
    void closed() {
        this.finished().countDown();
    }

    /**
     * Waits until the run closed everything it opened.
     *
     * @param patience how long to wait
     */
    void awaitedClosed(Duration patience) {
        waited(this.finished(), patience);
    }

    private static boolean waited(CountDownLatch latch, Duration patience) {
        try {
            return latch.await(patience.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return true;
        }
    }
}
