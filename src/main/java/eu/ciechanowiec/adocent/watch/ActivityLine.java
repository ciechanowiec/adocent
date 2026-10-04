package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.report.Console;
import eu.ciechanowiec.adocent.report.Progress;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

/**
 * The one line of progress a preview draws, kept out of the way of the report.
 *
 * <p>The progress is drawn on standard error and the report is written on standard output, and both
 * usually reach the same terminal. A line of the report is therefore written only while no progress
 * is drawn, and the progress is drawn again after it, so the two never share a line on the screen.
 *
 * <p>A run lasts for hours and adds a timed line for every update and every lint, so on a terminal
 * the opening of the report would scroll out of sight with the preview address in it. A terminal
 * therefore shows the newest timed lines alone: once one more arrives, the screen is cleared and the
 * opening is written again above them. A report going anywhere else is a record rather than a view
 * and keeps every line.
 */
final class ActivityLine {

    private static final int SHOWN = 15;

    private static final String CLEARED = "\033[H\033[2J";

    private static final String BREAK = "\n";

    private final Console console;

    private final ReentrantLock writing;

    private final AtomicReference<Optional<String>> label;

    private final AtomicReference<Progress> drawn;

    private final List<String> opening;

    private final Deque<String> recent;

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
        this.opening = new ArrayList<>();
        this.recent = new ArrayDeque<>();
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
     * Writes a line of the opening of the report, which a terminal keeps showing for the whole run.
     *
     * @param line the line to write
     */
    void opened(String line) {
        this.written(() -> this.kept(line));
    }

    /**
     * Writes a timed line of the report, which a terminal shows while it is among the newest.
     *
     * @param line the line to write
     */
    void timed(String line) {
        this.written(() -> this.added(line));
    }

    /**
     * Writes one line of the report.
     *
     * @param line the line to write
     */
    void write(String line) {
        this.written(() -> this.console.write(line));
    }

    private void kept(String line) {
        this.opening.add(line);
        this.console.write(line);
    }

    private void added(String line) {
        this.recent.addLast(line);
        if (this.recent.size() > SHOWN) {
            this.recent.removeFirst();
            this.console.write(this.redrawn().orElse(line));
        } else {
            this.console.write(line);
        }
    }

    /*
     * Only a terminal is cleared, and a stream that takes no escape sequence takes no clearing either,
     * so whether the screen is redrawn is decided by the decoration of standard output.
     */
    private Optional<String> redrawn() {
        return Optional.of(this.console.decoration().applied())
            .filter(Boolean::booleanValue)
            .map(_ -> CLEARED + String.join(BREAK, this.screen()));
    }

    private List<String> screen() {
        return Stream.concat(this.opening.stream(), this.recent.stream()).toList();
    }

    private void written(Runnable writes) {
        this.writing.lock();
        try {
            Objects.requireNonNull(this.drawn.get()).close();
            writes.run();
            this.drawn.set(this.progress());
        } finally {
            this.writing.unlock();
        }
    }

    private Progress progress() {
        return Objects.requireNonNull(this.label.get()).map(this.console::progress).orElseGet(Progress::hidden);
    }
}
