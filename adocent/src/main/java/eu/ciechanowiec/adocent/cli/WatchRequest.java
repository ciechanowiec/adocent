package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.document.engine.RubyRuntime;
import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.HostSystem;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.watch.BrowserOpening;
import eu.ciechanowiec.adocent.watch.InProcessWorker;
import eu.ciechanowiec.adocent.watch.WatchSession;
import eu.ciechanowiec.adocent.watch.WatchedDocument;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;

/**
 * Show one document in a browser and keep it current while it changes.
 *
 * <p>The request is performed in the run that was asked for it. The run serves the preview and keeps
 * it current for as long as it lasts, and a worker in the same process renders and lints each update
 * the way an HTML export and a lint would.
 *
 * @param document the document to show
 * @param shown    how the report names the document to the person who asked for it
 * @param browser  how the host opens the preview address
 */
public record WatchRequest(SafePath document, ShownPath shown, BrowserOpening browser) implements CommandRequest {

    private static final Duration PATIENCE = Duration.ofSeconds(5);

    private static final String STOPPING = "adocent-watch-stop";

    /**
     * Creates the request the command line makes, opening the browser of the host the process runs on.
     *
     * @param document the document to show
     * @param shown    how the report names the document
     * @return the request
     */
    static WatchRequest of(SafePath document, ShownPath shown) {
        return new WatchRequest(document, shown, BrowserOpening.of(HostSystem.current()));
    }

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        RubyRuntime.startingAhead();
        ProjectRepository repository = ProjectRepository.requiredAt(this.document().value());
        GitDirectories git = GitDirectories.of(repository, environment.account().git());
        try (
            InProcessWorker channel = InProcessWorker.started(
                this.document(), environment.account(), PATIENCE, environment.streams()
            )
        ) {
            kept(
                new WatchSession(
                    new WatchedDocument(repository, this.document(), this.name(), git), channel, this.browser(),
                    environment.streams()
                )
            );
        }
        return ExitCode.COMPLETED;
    }

    @Override
    public Optional<ProjectRepository> project(Path workingDirectory) {
        return ProjectRepository.discoveredFrom(this.document().value());
    }

    @Override
    public String description() {
        return "%s %s".formatted(CommandGrammar.WATCH, this.document().value());
    }

    @Override
    public String label() {
        return "Watching %s".formatted(this.name());
    }

    /*
     * The run is stopped by a signal, which ends the process once every shutdown hook has finished,
     * so the hook is what closes the preview and writes the summary. The run closes the worker itself
     * as well, which a run already closed leaves as it is. A run that ends otherwise takes its hook
     * back, unless the process is already shutting down and the hook is running.
     */
    private static void kept(WatchSession session) {
        Thread hook = Thread.ofVirtual().name(STOPPING).unstarted(session::stop);
        Runtime.getRuntime().addShutdownHook(hook);
        try {
            session.run();
        } finally {
            withdrawn(hook);
        }
    }

    private String name() {
        return this.shown().of(this.document().value());
    }

    private static void withdrawn(Thread hook) {
        try {
            Runtime.getRuntime().removeShutdownHook(hook);
        } catch (IllegalStateException _) {
            // The process is shutting down, and the hook is what is closing the preview.
        }
    }
}
