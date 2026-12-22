package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.report.StreamConsole;
import eu.ciechanowiec.adocent.report.Terminal;
import eu.ciechanowiec.adocent.worker.WorkerProject;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * A preview kept current from end to end: the real worker renders and lints in this process, the
 * preview server answers real requests on a local port, and the document is a real file the test
 * edits the way an author does. Every wait is on the condition it waits for, bounded by the timeout
 * every test carries.
 */
class WatchSessionTest {

    private static final String TEXT = """
        = Preview Title

        == First Section

        A paragraph of the first section.
        """;

    private static final String DOCUMENT = "README.adoc";

    private static final String OPENED = "opened.txt";

    private static final Pattern UPDATED = Pattern.compile("Updated in");

    private static final Duration PATIENCE = Duration.ofSeconds(45);

    private static final Duration JOIN_PATIENCE = Duration.ofSeconds(30);

    private static final Duration ARRIVAL = Duration.ofSeconds(2);

    private final ByteArrayOutputStream produced;

    private final StreamConsole console;

    WatchSessionTest() {
        this.produced = new ByteArrayOutputStream();
        this.console = new StreamConsole(
            new PrintWriter(this.produced, true, StandardCharsets.UTF_8),
            new PrintWriter(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
            new Terminal(false, false)
        );
    }

    @Test
    @SneakyThrows
    void keepsThePreviewCurrentWhileTheDocumentChanges(@TempDir Path workspace, @TempDir Path launchers) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        Path recording = launchers.resolve(OPENED);
        WatchSession session = this.session(project, opening(launchers, recording));
        try (Running _ = Running.of(session)) {
            this.awaited(() -> this.updates() == 1);
            assertTrue(page(session).contains("A paragraph of the first section."));
            this.awaited(() -> this.output().contains("Lint found"));
            project.written(DOCUMENT, TEXT + "\nA paragraph written later.\n");
            this.awaited(() -> this.updates() == 2);
            assertTrue(page(session).contains("A paragraph written later."));
        }
        assertEquals(session.address() + "\n", Files.readString(recording));
        assertTrue(
            this.output().contains("Stopped watching README.adoc after 2 successful updates and 0 failed updates")
        );
    }

    /*
     * The included file has to have stood unchanged for longer than a clock may take to tell two
     * changes apart before a rendering counts as having read what it holds now.
     */
    @Test
    @SneakyThrows
    void rendersOnceThoughTheRenderingNamesFilesNotWatchedBefore(@TempDir Path workspace, @TempDir Path launchers) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT + "\ninclude::part.adoc[]\n");
        project.written("part.adoc", "An included paragraph.\n");
        Instant settled = Instant.now().plus(RecordedDigests.SETTLING).plusMillis(1);
        this.awaited(() -> Instant.now().isAfter(settled));
        WatchSession session = this.session(project, opening(launchers, launchers.resolve(OPENED)));
        try (Running _ = Running.of(session)) {
            this.awaited(() -> this.output().contains("Lint found"));
            assertEquals(1, this.updates());
            project.written("part.adoc", "Another included paragraph.\n");
            this.awaited(() -> page(session).contains("Another included paragraph."));
        }
        assertTrue(this.output().contains("after 2 successful updates and 0 failed updates"), this.output());
    }

    @Test
    @SneakyThrows
    void keepsServingTheLastRenderingWhenAnUpdateFails(@TempDir Path workspace, @TempDir Path launchers) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        WatchSession session = this.session(project, opening(launchers, launchers.resolve(OPENED)));
        try (Running _ = Running.of(session)) {
            this.awaited(() -> this.updates() == 1);
            project.written(DOCUMENT, TEXT + "\ninclude::../outside.adoc[]\n");
            this.awaited(() -> this.output().matches("(?s).*Update failed after [0-9.]+s: Project path safety.*"));
            assertTrue(page(session).contains("A paragraph of the first section."));
        }
        assertTrue(this.output().contains("after 1 successful update and 1 failed update"), this.output());
    }

    @Test
    @SneakyThrows
    void updatesWhenASavePreservesSizeAndModificationTime(@TempDir Path workspace, @TempDir Path launchers) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        WatchSession session = this.session(project, opening(launchers, launchers.resolve(OPENED)));
        try (Running _ = Running.of(session)) {
            this.awaited(() -> this.updates() == 1);
            Path document = project.document().value();
            FileTime modified = Files.getLastModifiedTime(document);
            project.written(DOCUMENT, TEXT.replace("A paragraph", "My sentence"));
            Files.setLastModifiedTime(document, modified);
            this.awaited(() -> this.updates() == 2);
            assertTrue(page(session).contains("My sentence of the first section."));
        }
    }

    @Test
    void failsWhenTheWorkerStopsWithoutBeingAsked(@TempDir Path root) {
        WatchSession session = this.scripted(root, ScriptedWorker.ending());
        FailedRunException failed = assertThrows(FailedRunException.class, session::run);
        assertTrue(String.valueOf(failed.getMessage()).contains("preview worker stopped"), failed.getMessage());
        assertTrue(this.output().contains("No browser opened"), this.output());
        assertTrue(this.output().contains("Stopped watching"), this.output());
    }

    @Test
    void reportsAnUpdateWhoseFilesTheWorkerNeverSaw(@TempDir Path root) {
        ScriptedWorker worker = ScriptedWorker.answering("{\"update\":1,\"answer\":\"state-unseen\"}\n");
        try (Running _ = Running.of(this.scripted(root, worker))) {
            this.awaited(() -> this.output().contains("changed again before the preview read them"));
        }
        assertTrue(this.output().contains("after 0 successful updates and 1 failed update"), this.output());
    }

    @Test
    void showsNoLintTheClosingOfTheRunInterrupted(@TempDir Path root) {
        try (Running _ = Running.of(this.scripted(root, ScriptedWorker.interruptedOnClose()))) {
            this.awaited(() -> this.updates() == 1);
        }
        assertTrue(this.output().contains("Stopped watching"), this.output());
        assertFalse(this.output().contains("Lint failed"), this.output());
    }

    private WatchSession session(WorkerProject project, BrowserOpening browser) {
        ProjectRepository repository = new ProjectRepository(project.root());
        return new WatchSession(
            new WatchedDocument(repository, project.document(), DOCUMENT, GitDirectories.inRoot(project.root())),
            InProcessWorker.started(project.document(), IsolatedAccount.configured(), ARRIVAL, this.console),
            browser, this.console
        );
    }

    @SneakyThrows
    private WatchSession scripted(Path root, ScriptedWorker worker) {
        Files.createDirectories(root.resolve(".git"));
        Files.writeString(root.resolve(DOCUMENT), "= Title\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new WatchSession(
            new WatchedDocument(
                repository, repository.required(root.resolve(DOCUMENT)), DOCUMENT, GitDirectories.inRoot(root)
            ),
            worker, new BrowserOpening(List.of(), ""), this.console
        );
    }

    @SneakyThrows
    private static BrowserOpening opening(Path directory, Path recording) {
        Path launcher = directory.resolve("xdg-open");
        Files.writeString(launcher, "#!/bin/sh\nprintf '%s\\n' \"$1\" > " + recording + "\n");
        Files.setPosixFilePermissions(launcher, PosixFilePermissions.fromString("rwx------"));
        return new BrowserOpening(List.of("xdg-open"), directory.toString());
    }

    @SneakyThrows
    private static String page(WatchSession session) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(
                HttpRequest.newBuilder(URI.create(session.address() + "README.html")).build(),
                HttpResponse.BodyHandlers.ofString()
            ).body();
        }
    }

    private String output() {
        return this.produced.toString(StandardCharsets.UTF_8);
    }

    private long updates() {
        return UPDATED.matcher(this.output()).results().count();
    }

    private void awaited(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(PATIENCE);
        while (!condition.getAsBoolean() && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        assertTrue(condition.getAsBoolean(), this.output());
    }

    /*
     * A session running on a thread of its own, asked to stop and waited for when the test is done
     * with it, so the summary it writes on stopping is there to read afterwards.
     */
    private record Running(WatchSession session, Thread thread) implements AutoCloseable {

        static Running of(WatchSession session) {
            return new Running(session, Thread.ofVirtual().start(session::run));
        }

        @Override
        @SneakyThrows
        public void close() {
            this.session().stop();
            this.thread().join(JOIN_PATIENCE);
        }
    }
}
