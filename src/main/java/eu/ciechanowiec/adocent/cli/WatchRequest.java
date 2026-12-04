package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RuntimeSupply;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.watch.BrowserOpening;
import eu.ciechanowiec.adocent.watch.ContainerWorker;
import eu.ciechanowiec.adocent.watch.WatchSession;
import eu.ciechanowiec.adocent.watch.WatchedDocument;
import eu.ciechanowiec.adocent.worker.PreviewWorker;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;

/**
 * Show one document in a browser and keep it current while it changes.
 *
 * <p>The request is performed on both sides of the container boundary, as two halves of one run. On
 * the host it starts a container of its own, serves the preview, and keeps it current for as long as
 * the run lasts. Inside the runtime image it is that container, answering the requests its standard
 * input carries. It is therefore never handed over as a container command, because a container
 * command ends before the host reads what it produced, and this one is read while it runs.
 *
 * @param document the document to show
 * @param shown    how the report names the document to the person who asked for it
 * @param input    the standard input a run inside the runtime image reads its requests from
 * @param browser  how the host opens the preview address
 */
public record WatchRequest(SafePath document, ShownPath shown, InputStream input, BrowserOpening browser)
                          implements CommandRequest {

    private static final Duration PATIENCE = Duration.ofSeconds(5);

    private static final String STOPPING = "adocent-watch-stop";

    /**
     * Creates the request the command line makes, reading the standard input of the process and
     * opening the browser of the host the process runs on.
     *
     * @param document the document to show
     * @param shown    how the report names the document
     * @return the request
     */
    static WatchRequest of(SafePath document, ShownPath shown) {
        return new WatchRequest(document, shown, System.in, BrowserOpening.of(HostSystem.current()));
    }

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.crossingFor(this).ifPresentOrElse(
            invocation -> this.watched(invocation, environment),
            () -> this.served(environment.account(), environment)
        );
        return ExitCode.COMPLETED;
    }

    /*
     * The container the preview starts renders the document as a page and lints it, so it needs what
     * a lint needs and none of the tools a conversion finishes an export with.
     */
    @Override
    public Set<RuntimeSupply> needs() {
        return LintRequest.NEEDS;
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
     * so the hook is what closes the preview and writes the summary. The run closes the container
     * itself as well, which a run already closed leaves as it is. A run that ends otherwise takes
     * its hook back, unless the process is already shutting down and the hook is running.
     */
    private void watched(DockerInvocation invocation, ProjectEnvironment environment) {
        ProjectRepository repository = ProjectRepository.requiredAt(this.document().value());
        ContainerRun run = ContainerRun.of(
            repository, new ContainerCommand(CommandGrammar.WATCH, List.of(this.document()), List.of()),
            environment.account().git()
        );
        try (ContainerWorker channel = ContainerWorker.started(invocation, run, environment.streams())) {
            kept(
                new WatchSession(
                    new WatchedDocument(repository, this.document(), this.name(), run.git()), channel, this.browser(),
                    environment.streams()
                )
            );
        }
    }

    private static void kept(WatchSession session) {
        Thread hook = Thread.ofVirtual().name(STOPPING).unstarted(session::stop);
        Runtime.getRuntime().addShutdownHook(hook);
        try {
            session.run();
        } finally {
            withdrawn(hook);
        }
    }

    @SneakyThrows
    private void served(HostAccount account, ProjectEnvironment environment) {
        try (
            BufferedReader requests = new BufferedReader(new InputStreamReader(this.input(), StandardCharsets.UTF_8))
        ) {
            new PreviewWorker(this.document(), account, PATIENCE, environment::write).served(requests);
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
