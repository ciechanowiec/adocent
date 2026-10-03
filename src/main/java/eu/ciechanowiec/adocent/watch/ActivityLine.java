package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.report.Console;
import eu.ciechanowiec.adocent.report.Progress;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The one line of progress a preview draws, kept out of the way of the report.
 *
 * <p>The progress is drawn on standard error and the report is written on standard output, and both
 * usually reach the same terminal. A line of the report is therefore written only while no progress
 * is drawn, and the progress is drawn again after it, so the two never share a line on the screen.
 */
final class ActivityLine {

    private final Console console;

    private final ReentrantLock writing;

    private final AtomicReference<Optional<String>> label;

    private final AtomicReference<Progress> drawn;

    /**
     * Starts with no progress drawn.
     *
     * @param console where the progress is drawn and the report written
     */
    ActivityLine(Console console) {
        this.console = console;
        this.writing = new ReentrantLock();
        this.label = new AtomicReference<>(Optional.empty());
        this.drawn = new AtomicReference<>(Progress.hidden());
    }

    /**
     * Draws the given progress, or none.
     *
     * @param wanted what the run is doing, or nothing when it is waiting for a change
     */
    void show(Optional<String> wanted) {
        this.writing.lock();
        try {
            Objects.requireNonNull(this.drawn.get()).close();
            this.label.set(wanted);
            this.drawn.set(this.progress());
        } finally {
            this.writing.unlock();
        }
    }

    /**
     * Writes one line of the report.
     *
     * @param line the line to write
     */
    void write(String line) {
        this.writing.lock();
        try {
            Objects.requireNonNull(this.drawn.get()).close();
            this.console.write(line);
            this.drawn.set(this.progress());
        } finally {
            this.writing.unlock();
        }
    }

    private Progress progress() {
        return Objects.requireNonNull(this.label.get()).map(this.console::progress).orElseGet(Progress::hidden);
    }
}
