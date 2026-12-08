package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import eu.ciechanowiec.adocent.report.StreamConsole;
import eu.ciechanowiec.adocent.report.Terminal;
import eu.ciechanowiec.adocent.worker.WorkerProject;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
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
 * The worker of a preview is the real one, run in this process and reached through real pipes, and the
 * answers it gives only under conditions a test can't arrange on demand are played by a script
 * reached through the same kind of pipe.
 */
class WorkerChannelTest {

    private static final String RENDERED = "{\"update\":1,\"answer\":\"rendered\",\"html\":\"<p>x</p>\","
        + "\"marks\":[[\"README.adoc\",1]],\"files\":[\"README.adoc\"]}\n";

    private static final String LINTED = "{\"update\":1,\"answer\":\"linted\",\"findings\":[]}\n";

    private static final String STRAY = "a stray complaint\n";

    private static final String LINT_FAILED
        = "{\"update\":1,\"answer\":\"lint-failed\",\"reason\":\"no vocabulary\"}\n";

    private static final String BLANK = "\n";

    private static final String TEXT = """
        = Channel Title

        A paragraph the worker renders.
        """;

    private static final long WAIT_SECONDS = 10;

    private static final Duration ARRIVAL = Duration.ofSeconds(2);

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
    void answersEveryRequestUntilTheChannelClosesAndThenEnds(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        InProcessWorker worker = started(project);
        try (worker) {
            assertTrue(worker.sent(realRequest(project)));
            String rendered = String.valueOf(worker.answers().readLine());
            assertTrue(rendered.contains("\"answer\":\"rendered\""), rendered);
            assertTrue(rendered.contains("A paragraph the worker renders."), rendered);
        }
        assertFalse(worker.sent(realRequest(project)));
        assertTrue(drained(worker));
    }

    @Test
    @SneakyThrows
    void reportsWhatStoppedTheWorkerAndEndsItsAnswers(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        try (InProcessWorker worker = started(project)) {
            assertTrue(worker.sent("not a request"));
            assertEquals(0, worker.answers().lines().count());
            assertTrue(eventually(() -> this.reported().contains("The preview worker stopped: ")), this.reported());
        }
    }

    /*
     * A closing that was interrupted stops waiting for the worker at once, keeps the interruption for
     * whoever asked for it, and leaves the worker ending on its own.
     */
    @Test
    void keepsTheInterruptionOfTheClosing(@TempDir Path workspace) {
        WorkerProject project = WorkerProject.initialized(workspace, TEXT);
        InProcessWorker worker = started(project);
        Instant started = Instant.now();
        try (worker) {
            Thread.currentThread().interrupt();
        }
        assertTrue(Thread.interrupted());
        assertTrue(Duration.between(started, Instant.now()).compareTo(PATIENCE) < 0);
        assertTrue(drained(worker));
    }

    @Test
    @SneakyThrows
    void answersTheRenderingOfTheUpdateItAskedForAndHandsOnTheRest() {
        BlockingQueue<WorkerAnswer> lints = new LinkedBlockingQueue<>();
        BlockingQueue<String> strays = new LinkedBlockingQueue<>();
        try (
            ScriptedWorker worker = ScriptedWorker.answering(RENDERED + LINTED + BLANK + LINT_FAILED + STRAY);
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
    void answersNothingOnceTheOtherSideEnded() {
        try (
            ScriptedWorker worker = ScriptedWorker.ending();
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
    void stopsWaitingForAnAnswerWhenReleased() {
        try (
            ScriptedWorker worker = ScriptedWorker.answering("");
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

    private InProcessWorker started(WorkerProject project) {
        return InProcessWorker.started(project.document(), IsolatedAccount.configured(), ARRIVAL, this.console);
    }

    private static String realRequest(WorkerProject project) {
        return new UpdateRequest(1, FileDigests.read(project.root(), List.of(WorkerProject.DOCUMENT))).line();
    }

    /*
     * Reads the answers to their end, which comes only once the worker has ended, and tells whether
     * every line left was an answer and the worker then took no further request.
     */
    private static boolean drained(InProcessWorker worker) {
        boolean answered = worker.answers().lines().allMatch(line -> line.startsWith("{\"update\""));
        return answered && !worker.sent("{}");
    }

    private String reported() {
        return this.reported.toString(StandardCharsets.UTF_8);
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
