package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.DockerCommand;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RuntimeImage;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.report.StreamConsole;
import eu.ciechanowiec.adocent.report.Terminal;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The container side of a preview is a real executable of the test's own, which the operating system
 * starts the way it starts the docker command, so what crosses the channel crossed a real process
 * boundary and no Docker daemon is asked for anything.
 */
class WorkerChannelTest {

    private static final String RENDERED = "{\"update\":1,\"answer\":\"rendered\",\"html\":\"<p>x</p>\","
        + "\"marks\":[[\"README.adoc\",1]],\"files\":[\"README.adoc\"]}\n";

    private static final String LINTED = "{\"update\":1,\"answer\":\"linted\",\"findings\":[]}\n";

    private static final String STRAY = "a stray complaint\n";

    private static final String LINT_FAILED
        = "{\"update\":1,\"answer\":\"lint-failed\",\"reason\":\"no vocabulary\"}\n";

    private static final String BLANK = "\n";

    private static final long WAIT_SECONDS = 10;

    private static final Duration PATIENCE = Duration.ofSeconds(WAIT_SECONDS);

    private final ByteArrayOutputStream reported;

    private final StreamConsole console;

    WorkerChannelTest() {
        this.reported = new ByteArrayOutputStream();
        this.console = new StreamConsole(
            new PrintWriter(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
            new PrintWriter(this.reported, true, StandardCharsets.UTF_8),
            new Terminal(false, false)
        );
    }

    @Test
    @SneakyThrows
    void startsTheContainerOfTheWatchCommandWithEveryPropertyOfAContainerCommand(
        @TempDir Path root, @TempDir Path directory
    ) {
        ScriptedDocker docker = ScriptedDocker.answering(directory, "");
        ContainerWorker.started(docker.invocation(), ScriptedDocker.run(root), this.console).close();
        assertEquals(
            List.of(
                "run", "--rm", "--interactive", "--network", "none", "--cap-drop", "ALL",
                "--mount", "type=bind,\"source=" + root + "\",target=/workspace", "--workdir", "/workspace",
                ScriptedDocker.IMAGE, "watch", "/workspace/README.adoc"
            ),
            Files.readAllLines(docker.arguments())
        );
    }

    @Test
    void passesOnWhatTheContainerReportsWhileItRuns(@TempDir Path root, @TempDir Path directory) {
        ScriptedDocker docker = ScriptedDocker.answering(directory, "");
        try (
            ContainerWorker worker = ContainerWorker.started(
                docker.invocation(), ScriptedDocker.run(root), this.console
            )
        ) {
            assertTrue(eventually(() -> this.reported.toString(StandardCharsets.UTF_8).contains("a diagnostic")));
            assertTrue(worker.sent("{}"));
        }
    }

    @Test
    @SneakyThrows
    void carriesEveryRequestToTheContainerUntilTheChannelCloses(@TempDir Path root, @TempDir Path directory) {
        ScriptedDocker docker = ScriptedDocker.answering(directory, "");
        ContainerWorker worker = ContainerWorker.started(docker.invocation(), ScriptedDocker.run(root), this.console);
        try (worker) {
            assertTrue(worker.sent("first"));
            assertTrue(worker.sent("second"));
        }
        assertEquals(List.of("first", "second"), Files.readAllLines(docker.requests()));
        assertFalse(worker.sent("third"));
    }

    /*
     * A container that goes on running after its input closed is ended by the closing itself, and
     * a closing that was interrupted keeps the interruption for whoever asked for it.
     */
    @Test
    void endsAContainerIgnoringItsClosedInputAndKeepsTheInterruption(@TempDir Path root, @TempDir Path directory) {
        ScriptedDocker docker = ScriptedDocker.stubborn(directory);
        ContainerWorker worker = ContainerWorker.started(docker.invocation(), ScriptedDocker.run(root), this.console);
        Path pid = directory.resolve(ScriptedDocker.PID);
        try (worker) {
            assertTrue(eventually(() -> Files.exists(pid)));
            Thread.currentThread().interrupt();
        }
        assertTrue(Thread.interrupted());
        assertTrue(eventually(() -> ProcessHandle.of(identifier(pid)).filter(ProcessHandle::isAlive).isEmpty()));
    }

    @SneakyThrows
    private static long identifier(Path pid) {
        return Long.parseLong(Files.readString(pid).strip());
    }

    @Test
    void refusesToStartWhenDockerCannotServeTheContainer(@TempDir Path root) {
        DockerInvocation missing = new DockerInvocation(
            new DockerCommand("/nonexistent/docker-that-is-not-installed"), new RuntimeImage(ScriptedDocker.IMAGE),
            new HostSystem("Mac OS X")
        );
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> ContainerWorker.started(missing, ScriptedDocker.run(root), this.console)
                .close()
        );
        assertTrue(
            String.valueOf(refused.getMessage()).contains("docker command is not available"), refused.getMessage()
        );
    }

    @Test
    @SneakyThrows
    void answersTheRenderingOfTheUpdateItAskedForAndHandsOnTheRest(@TempDir Path root, @TempDir Path directory) {
        ScriptedDocker docker = ScriptedDocker.answering(directory, RENDERED + LINTED + BLANK + LINT_FAILED + STRAY);
        BlockingQueue<WorkerAnswer> lints = new LinkedBlockingQueue<>();
        BlockingQueue<String> strays = new LinkedBlockingQueue<>();
        try (
            ContainerWorker worker = ContainerWorker.started(
                docker.invocation(), ScriptedDocker.run(root), this.console
            );
            WorkerLink link = new WorkerLink(worker, new LintAnswers(lints::add, lints::add), strays::add)
        ) {
            Optional<WorkerAnswer> answer = link.rendered(request());
            assertInstanceOf(Rendered.class, answer.orElseThrow());
            assertInstanceOf(Linted.class, lints.poll(WAIT_SECONDS, TimeUnit.SECONDS));
            assertInstanceOf(LintFailed.class, lints.poll(WAIT_SECONDS, TimeUnit.SECONDS));
            assertEquals("a stray complaint", strays.poll(WAIT_SECONDS, TimeUnit.SECONDS));
            assertFalse(link.ended());
        }
    }

    @Test
    void answersNothingOnceTheOtherSideEnded(@TempDir Path root, @TempDir Path directory) {
        ScriptedDocker docker = ScriptedDocker.ending(directory);
        try (
            ContainerWorker worker = ContainerWorker.started(
                docker.invocation(), ScriptedDocker.run(root), this.console
            );
            WorkerLink link = new WorkerLink(
                worker, new LintAnswers(
                    new LinkedBlockingQueue<Linted>()::add, new LinkedBlockingQueue<LintFailed>()::add
                ),
                new ArrayList<String>()::add
            )
        ) {
            assertEquals(Optional.empty(), link.rendered(request()));
            assertTrue(eventually(link::ended));
            assertEquals(Optional.empty(), link.rendered(request()));
        }
    }

    /*
     * The release comes from another thread once the caller is seen waiting, which is the moment a
     * request to stop reaches a run whose update the other side never answers.
     */
    @Test
    void stopsWaitingForAnAnswerWhenReleased(@TempDir Path root, @TempDir Path directory) {
        ScriptedDocker docker = ScriptedDocker.answering(directory, "");
        try (
            ContainerWorker worker = ContainerWorker.started(
                docker.invocation(), ScriptedDocker.run(root), this.console
            );
            WorkerLink link = new WorkerLink(
                worker, new LintAnswers(
                    new LinkedBlockingQueue<Linted>()::add, new LinkedBlockingQueue<LintFailed>()::add
                ),
                new ArrayList<String>()::add
            )
        ) {
            Thread waiting = Thread.currentThread();
            Thread.ofVirtual().start(() -> releasedOnceWaiting(link, waiting));
            assertEquals(Optional.empty(), link.rendered(request()));
        }
    }

    private static void releasedOnceWaiting(WorkerLink link, Thread waiting) {
        eventually(() -> waiting.getState() == Thread.State.WAITING);
        link.released();
    }

    private static UpdateRequest request() {
        return new UpdateRequest(1, FileDigests.of(Map.of("README.adoc", "0123")));
    }

    private static boolean eventually(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(PATIENCE);
        while (!condition.getAsBoolean() && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        return condition.getAsBoolean();
    }
}
