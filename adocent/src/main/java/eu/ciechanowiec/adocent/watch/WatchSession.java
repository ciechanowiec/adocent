package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.RenderFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.StateUnseen;
import eu.ciechanowiec.adocent.report.Console;
import eu.ciechanowiec.adocent.report.Elapsed;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * One preview kept current, from the moment its server listens to the moment it stops.
 *
 * <p>The watched files are read four times a second on the thread the run was started on, and an
 * update is handed to the other side whenever the schedule says one is due. The thread waits for the
 * rendering, so updates run one at a time, and a change made meanwhile is found by the first reading
 * after it. The lint answers arrive on the thread reading the exchange and go straight to the display.
 *
 * <p>The run ends when it is asked to stop, and fails when the other side ends without being asked.
 * Both close the preview server and the other side and write the summary. The other side may end a
 * moment before the request to stop arrives, because a signal from the terminal reaches it at the
 * same time, so an end of the other side is read as a failure only once that moment has passed.
 */
public final class WatchSession {

    private static final Duration POLL = Duration.ofMillis(250);

    private static final Duration GRACE = Duration.ofSeconds(2);

    private static final Duration STOP_PATIENCE = Duration.ofSeconds(20);

    private static final String UNSEEN
        = "The saved files changed again before the preview read them, so the next change updates the preview";

    private final BrowserOpening browser;

    private final WatchedFiles watched;

    private final PreviewDisplay display;

    private final WorkerLink link;

    private final AtomicLong updates;

    private final StopSignal signal;

    /**
     * Starts the preview server of a preview, ready to run.
     *
     * @param document the document the preview shows
     * @param channel  the connection to the side that renders and lints
     * @param browser  how the preview address is opened
     * @param console  where the report is written
     * @throws FailedRunException when the preview server can't start
     */
    public WatchSession(WatchedDocument document, WorkerChannel channel, BrowserOpening browser, Console console) {
        this.browser = browser;
        this.watched = new WatchedFiles(document.repository().root(), document.relative(), document.git());
        this.display = new PreviewDisplay(document, console);
        this.updates = new AtomicLong();
        this.signal = new StopSignal();
        this.link = new WorkerLink(
            channel, new LintAnswers(
                this.whileOpen(this.display::linted), this.whileOpen(this.display::unlinted)
            ),
            console::report
        );
    }

    /**
     * Gives the preview address.
     *
     * @return the address a browser opens the preview at
     */
    public String address() {
        return this.display.address();
    }

    /**
     * Keeps the preview current until it is asked to stop.
     *
     * @throws FailedRunException when the other side ends without the run being asked to stop
     */
    public void run() {
        try {
            this.display.opened(this.browser);
            this.watched();
        } finally {
            this.closed();
        }
    }

    /**
     * Asks the run to stop and waits until it has closed everything it opened.
     */
    public void stop() {
        this.signal.requested();
        this.link.released();
        this.signal.awaitedClosed(STOP_PATIENCE);
    }

    private void watched() {
        AtomicReference<UpdateSchedule> schedule = new AtomicReference<>(UpdateSchedule.from(this.watched.current()));
        while (!this.signal.awaited(Duration.ZERO)) {
            this.polled(schedule);
            if (this.link.ended() && !this.signal.awaited(GRACE)) {
                throw new FailedRunException("The preview worker stopped while watch was running");
            }
            this.signal.awaited(POLL);
        }
    }

    private void polled(AtomicReference<UpdateSchedule> schedule) {
        Instant now = Instant.now();
        UpdateSchedule next = Objects.requireNonNull(schedule.get()).observed(this.watched.current(), now);
        schedule.set(next.due(now) ? next.started() : next);
        if (next.due(now)) {
            this.updated(next.seen()).map(next::finished).ifPresent(schedule::set);
        }
    }

    /*
     * A rendering names the files it read, and the ones it named for the first time join the watched
     * files. They are recorded as converted along with the rest, because joining the watched files is
     * no change and starts no update of its own.
     */
    private Optional<FileDigests> updated(FileDigests states) {
        UpdateRequest request = new UpdateRequest(
            this.updates.incrementAndGet(), WatchedFiles.shared(states), this.display.committed()
        );
        this.display.updating();
        Instant started = Instant.now();
        Optional<WorkerAnswer> answer = this.link.rendered(request);
        if (answer.isEmpty()) {
            this.display.settled();
        }
        return answer.flatMap(given -> this.answered(given, states, started));
    }

    /*
     * Only the answers about a rendering arrive here, because the link hands the answers about a lint
     * to the display on its own. An update whose files the image never saw is a failure only while
     * the files still stand as the update read them. Once they changed, the next update is already due
     * and the update that missed them changed nothing.
     */
    private Optional<FileDigests> answered(WorkerAnswer answer, FileDigests states, Instant started) {
        Duration took = Duration.between(started, Instant.now());
        if (answer instanceof Rendered rendered) {
            this.watched.referencing(rendered.files());
            this.display.shown(rendered, took);
            return Optional.of(this.watched.read(states, started));
        }
        this.unrendered(answer, states, took);
        return Optional.empty();
    }

    private void unrendered(WorkerAnswer answer, FileDigests states, Duration took) {
        Optional<String> reason = answer instanceof RenderFailed failed
            ? Optional.of(failed.reason())
            : Optional.of(UNSEEN).filter(_ -> answer instanceof StateUnseen && this.watched.current().equals(states));
        reason.ifPresentOrElse(failure -> this.display.failed(failure, took), this.display::settled);
    }

    /*
     * Ending the other side ends the lint it is running, which answers that it was interrupted. A run
     * that is closing has asked for that, so what a lint answers from then on is not shown.
     */
    private <T> Consumer<T> whileOpen(Consumer<T> shown) {
        return answer -> Optional.of(answer).filter(_ -> !this.signal.closing().get()).ifPresent(shown);
    }

    /*
     * Closing happens once, on whichever path gets there first. The preview is told it stopped before
     * its server closes, so it shows that rather than a broken connection.
     */
    private void closed() {
        if (this.signal.claimed()) {
            this.link.close();
            this.display.closed(Elapsed.since(this.signal.since()));
            this.signal.closed();
        }
    }
}
