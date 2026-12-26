package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.watch.BrowserOpening;
import eu.ciechanowiec.adocent.worker.WorkerProject;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * A preview is served and kept current by the run that was asked for it, and the request works on the
 * repository it was run in. The run is stopped here by an interruption, which it reads as a request to
 * stop, because the signal a person sends would end the test process along with it.
 */
class WatchRequestTest {

    private static final String TEXT = "= Preview Title\n\nA paragraph.\n";

    private static final Duration PATIENCE = Duration.ofSeconds(45);

    private final ByteArrayOutputStream produced;

    private final ConsoleStreams streams;

    WatchRequestTest() {
        this.produced = new ByteArrayOutputStream();
        this.streams = new ConsoleStreams(
            new PrintStream(this.produced, true, StandardCharsets.UTF_8),
            new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
            false
        );
    }

    @Test
    @SneakyThrows
    void servesThePreviewInThisProcessUntilAskedToStop(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        WatchRequest request = new WatchRequest(
            project.document(), new ShownPath(workspace), new BrowserOpening(List.of(), "")
        );
        ProjectEnvironment environment = new ProjectEnvironment(
            this.streams, workspace, IsolatedAccount.configured()
        );
        CompletableFuture<ExitCode> ended = new CompletableFuture<>();
        Thread running = Thread.ofVirtual().start(() -> ended.complete(request.performedIn(environment)));
        this.awaited(() -> this.output().contains("Updated in"));
        running.interrupt();
        assertEquals(ExitCode.COMPLETED, ended.get());
        assertTrue(this.output().contains("Stopped watching README.adoc after 1 successful update"), this.output());
    }

    @Test
    void worksOnTheProjectOfItsDocument(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        WatchRequest request = WatchRequest.of(project.document(), new ShownPath(workspace));
        assertEquals(
            Optional.of(new ProjectRepository(workspace)), request.project(workspace.resolveSibling("elsewhere"))
        );
    }

    @Test
    void describesItselfTheWayThePersonWroteIt(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        WatchRequest request = WatchRequest.of(project.document(), new ShownPath(workspace));
        assertEquals("watch " + project.document().value(), request.description());
        assertEquals("Watching README.adoc", request.label());
    }

    private String output() {
        return this.produced.toString(StandardCharsets.UTF_8);
    }

    private void awaited(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(PATIENCE);
        while (!condition.getAsBoolean() && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        assertTrue(condition.getAsBoolean(), this.output());
    }
}
