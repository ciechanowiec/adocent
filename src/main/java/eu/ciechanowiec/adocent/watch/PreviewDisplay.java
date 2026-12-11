package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.report.Console;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.WatchReport;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.UnaryOperator;
import tools.jackson.databind.JsonNode;

/**
 * What the person watching a run sees of it: the report and the progress on the terminal, and the
 * preview in the browser.
 *
 * <p>Every change of the run reaches both places through here, so the terminal and the preview never
 * tell two stories. The findings of a lint reach them only when the lint is of the rendering the
 * preview shows, because findings of any other rendering would be pinned on the wrong blocks.
 */
final class PreviewDisplay {

    private final Console console;

    private final WatchReport report;

    private final ActivityLine activity;

    private final PreviewEvents events;

    private final PreviewServer server;

    private final AtomicLong shown;

    private final UpdateTally tally;

    /**
     * Starts the preview server of a document.
     *
     * @param document the document the preview shows
     * @param console  where the report is written
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the preview server can't start
     */
    PreviewDisplay(WatchedDocument document, Console console) {
        this.console = console;
        this.report = new WatchReport(document.name());
        this.activity = new ActivityLine(console);
        this.events = new PreviewEvents(PreviewState.initial(document.name()));
        this.server = PreviewServer.started(document.repository(), document.document(), this.events);
        this.shown = new AtomicLong(-1);
        this.tally = new UpdateTally();
    }

    String address() {
        return this.server.address();
    }

    /**
     * Names the committed objects whose bytes the preview already holds.
     *
     * @return the name of every committed object held for the rendering shown
     */
    Set<String> committed() {
        return this.server.held();
    }

    /**
     * Writes where the preview is and opens it.
     *
     * @param browser how the preview address is opened
     */
    void opened(BrowserOpening browser) {
        this.activity.write(this.report.opened(this.address(), this.console.decoration()));
        browser.unopened(this.address()).ifPresent(
            said -> this.activity.write(this.report.unopened(this.address(), said, this.console.decoration()))
        );
    }

    void updating() {
        this.changed(PreviewState::updateStarted);
    }

    void shown(Rendered rendered, Duration took) {
        this.server.serving(rendered.html(), rendered.pictures(), rendered.blobs());
        this.shown.set(rendered.update());
        this.tally.succeeded().incrementAndGet();
        LocalTime at = clock();
        JsonNode pictures = this.server.shown(rendered.pictures(), rendered.update());
        this.changed(
            state -> state.rendered(
                new ShownRendering(
                    rendered.update(), this.server.renderingUrl(rendered.update()), WatchReport.written(at),
                    rendered.marks(), rendered.changes(), pictures
                )
            )
        );
        this.activity.timed(this.report.updated(at, new Elapsed(took), this.console.decoration()));
    }

    void failed(String reason, Duration took) {
        this.tally.failed().incrementAndGet();
        this.changed(state -> state.failed(reason));
        this.activity.timed(this.report.failed(clock(), new Elapsed(took), reason, this.console.decoration()));
    }

    void settled() {
        this.changed(PreviewState::settled);
    }

    /**
     * Shows the findings of a lint, when the lint is of the rendering the preview shows.
     *
     * @param linted the answer holding the findings
     */
    void linted(Linted linted) {
        if (linted.update() == this.shown.get()) {
            this.changed(state -> state.linted(new ShownFindings(linted.update(), linted.findings())));
            this.activity.timed(
                this.report.linted(
                    clock(), counted(linted.findings(), "error"), counted(linted.findings(), "warning"),
                    this.console.decoration()
                )
            );
        }
    }

    /**
     * Shows why a lint ended without a verdict, when the lint is of the rendering the preview shows.
     *
     * @param failed the answer holding the reason
     */
    void unlinted(LintFailed failed) {
        if (failed.update() == this.shown.get()) {
            this.changed(state -> state.unlinted(failed.reason()));
            this.activity.timed(this.report.unlinted(clock(), failed.reason(), this.console.decoration()));
        }
    }

    /**
     * Tells the preview the run stopped, closes its server, and writes the summary.
     *
     * @param elapsed how long the run took
     */
    void closed(Elapsed elapsed) {
        this.changed(PreviewState::closed);
        this.server.close();
        this.activity.write(
            this.report.closed(
                this.tally.succeeded().get(), this.tally.failed().get(), elapsed, this.console.decoration()
            )
        );
    }

    private void changed(UnaryOperator<PreviewState> change) {
        PreviewState state = this.events.changed(change);
        this.activity.show(this.labelOf(state));
    }

    private Optional<String> labelOf(PreviewState state) {
        if (state.update().running()) {
            return Optional.of("Updating %s".formatted(this.report.document()));
        }
        return state.lint().running() ? Optional.of("Linting %s".formatted(this.report.document())) : Optional.empty();
    }

    /*
     * The report and the preview name the time the way the person reading them reads a clock, which
     * is in the zone of the host.
     */
    private static LocalTime clock() {
        return LocalTime.now(ZoneId.systemDefault());
    }

    private static long counted(JsonNode findings, String severity) {
        return findings.valueStream().filter(finding -> severity.equals(finding.path("severity").asString())).count();
    }

    /*
     * How many updates rendered and how many failed, counted from the threads that see them end.
     */
    private record UpdateTally(AtomicLong succeeded, AtomicLong failed) {

        private UpdateTally() {
            this(new AtomicLong(), new AtomicLong());
        }
    }
}
