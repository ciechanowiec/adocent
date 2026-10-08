package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.preview.FileStates;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import eu.ciechanowiec.adocent.preview.WorkerAnswer;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Rendered;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.channels.Channels;
import java.nio.channels.Pipe;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PreviewWorkerShutdownTest {

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    @Test
    @SneakyThrows
    void finishesAnAdmittedLintReplyBeforeReturning(@TempDir Path directory) {
        WorkerProject project = WorkerProject.initialized(directory, "= Preview\n\nA paragraph.\n");
        Path file = directory.resolve("answers.txt");
        HeldOutput output = new HeldOutput(Files.newBufferedWriter(file));
        Pipe pipe = Pipe.open();
        PreviewWorker worker = new PreviewWorker(
            project.document(), IsolatedAccount.configured(), PATIENCE, output::written
        );
        Thread serving = Thread.ofVirtual().uncaughtExceptionHandler((_, failure) -> output.failures().add(failure))
            .start(() -> served(worker, pipe.source(), output.writer()));
        try {
            Thread linting = linting(project, pipe.sink(), output);
            assertTrue(draining(serving), "The worker returned without draining its admitted reply");
            output.released().countDown();
            assertTrue(linting.join(PATIENCE), "The lint did not terminate");
        } finally {
            output.released().countDown();
            assertTrue(serving.join(PATIENCE), "The worker did not terminate");
        }
        assertEquals(List.of(), output.failures());
        List<String> answers = Files.readAllLines(file);
        assertEquals(2, answers.size());
        assertInstanceOf(Rendered.class, WorkerAnswer.of(answers.getFirst()));
        assertInstanceOf(Linted.class, WorkerAnswer.of(answers.getLast()));
    }

    @SneakyThrows
    private static void served(PreviewWorker worker, Pipe.SourceChannel source, BufferedWriter output) {
        try (
            output;
            BufferedReader requests = new BufferedReader(
                new InputStreamReader(Channels.newInputStream(source), StandardCharsets.UTF_8)
            )
        ) {
            worker.served(requests);
        }
    }

    @SneakyThrows
    private static Thread linting(WorkerProject project, Pipe.SinkChannel sink, HeldOutput output) {
        try (
            BufferedWriter requests = new BufferedWriter(
                new OutputStreamWriter(Channels.newOutputStream(sink), StandardCharsets.UTF_8)
            )
        ) {
            requests.write(
                new UpdateRequest(1, FileStates.read(project.root(), List.of(WorkerProject.DOCUMENT))).line()
            );
            requests.newLine();
            requests.flush();
            Thread linting = output.linting().poll(PATIENCE.toSeconds(), TimeUnit.SECONDS);
            assertNotNull(linting, "The lint did not reach its reply");
            return linting;
        }
    }

    /*
     * Waiting alone could mean the worker has not read EOF yet. Its stack identifies the closing
     * boundary, so releasing the callback cannot accidentally let shutdown miss the overlap.
     */
    private static boolean draining(Thread thread) {
        Instant deadline = Instant.now().plus(PATIENCE);
        while (!atClose(thread) && thread.isAlive() && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        return atClose(thread);
    }

    private static boolean atClose(Thread thread) {
        return thread.getState() == Thread.State.WAITING && Arrays.stream(thread.getStackTrace()).anyMatch(
            frame -> WorkerAnswers.class.getName().equals(frame.getClassName()) && "close".equals(frame.getMethodName())
        );
    }

    /*
     * Writes to a real file, holding the lint's admitted callback before its first write. Closing
     * the request pipe must neither interrupt that callback nor close its writer underneath it.
     */
    private record HeldOutput(
        BufferedWriter writer, CountDownLatch released, List<Throwable> failures, BlockingQueue<Thread> linting
    ) {

        private HeldOutput(BufferedWriter writer) {
            this(writer, new CountDownLatch(1), new CopyOnWriteArrayList<>(), new LinkedBlockingQueue<>());
        }

        @SneakyThrows
        void written(String line) {
            if (WorkerAnswer.of(line) instanceof Linted) {
                Thread current = Thread.currentThread();
                current.setUncaughtExceptionHandler((_, failure) -> this.failures().add(failure));
                this.linting().add(current);
                assertTrue(this.released().await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
            }
            this.writer().write(line);
            this.writer().newLine();
            this.writer().flush();
        }
    }
}
