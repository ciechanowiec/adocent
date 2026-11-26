package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WorkerAnswersTest {

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    @Test
    @SneakyThrows
    void writesAnswersWhileOpen(@TempDir Path directory) {
        Path file = directory.resolve("answers.txt");
        try (
            BufferedWriter output = Files.newBufferedWriter(file);
            WorkerAnswers answers = new WorkerAnswers(line -> written(output, line))
        ) {
            answers.written("first");
            answers.written("second");
        }
        assertEquals("first\nsecond\n", Files.readString(file));
    }

    /*
     * A real lint reaches its reply, then remains active across shutdown even after interruption.
     * Its output is closed before delivery is released. Joining the actual executor thread makes
     * an uncaught failure part of the verdict, rather than noise after a passing test.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @SneakyThrows
    void discardsALintReplyThatOutlivesShutdown(boolean failed, @TempDir Path directory) {
        WorkerProject project = WorkerProject.initialized(directory, "= Preview\n\nA paragraph.\n");
        if (failed) {
            Files.delete(directory.resolve(".adocent/vocabulary.txt"));
        }
        Path file = directory.resolve("answers.txt");
        HeldDelivery delivery = new HeldDelivery();
        try {
            Thread linting = closedWhileLinting(project, file, delivery);
            assertTrue(linting.isAlive(), "Shutdown waited for the lint to finish");
            delivery.released().countDown();
            assertTrue(linting.join(PATIENCE), "The lint did not terminate");
            assertEquals(List.of(), delivery.failures());
            assertEquals("", Files.readString(file));
        } finally {
            delivery.released().countDown();
        }
    }

    @SneakyThrows
    private static Thread closedWhileLinting(WorkerProject project, Path file, HeldDelivery delivery) {
        try (BufferedWriter output = Files.newBufferedWriter(file)) {
            return linting(project, output, delivery);
        }
    }

    @SneakyThrows
    private static Thread linting(WorkerProject project, BufferedWriter output, HeldDelivery delivery) {
        WorkerAnswers answers = new WorkerAnswers(line -> written(output, line));
        PreviewLint lint = new PreviewLint(
            new ProjectRepository(project.root()), project.document(), IsolatedAccount.configured(),
            line -> delivery.written(answers, line)
        );
        try (LintTurns<RenderedState> turns = new LintTurns<>(lint::linted); answers) {
            turns.offer(
                project.rendered(
                    new UpdateRequest(1, FileDigests.read(project.root(), List.of(WorkerProject.DOCUMENT)))
                )
            );
            Thread linting = delivery.started().poll(PATIENCE.toSeconds(), TimeUnit.SECONDS);
            assertNotNull(linting, "The lint did not reach its reply");
            return linting;
        }
    }

    @Test
    @SneakyThrows
    void finishesAnAdmittedWriteBeforeAllowingTheOutputToClose(@TempDir Path directory) {
        Path file = directory.resolve("answers.txt");
        HeldDelivery delivery = new HeldDelivery();
        try (BufferedWriter output = Files.newBufferedWriter(file)) {
            finishedWhileClosing(output, delivery);
            assertEquals(List.of(), delivery.failures());
            assertEquals("complete\n", Files.readString(file));
        }
    }

    private static void finishedWhileClosing(BufferedWriter output, HeldDelivery delivery) {
        WorkerAnswers answers = new WorkerAnswers(
            line -> {
                delivery.awaited();
                written(output, line);
            }
        );
        try (answers) {
            writtenWhileClosing(answers, output, delivery);
        }
    }

    @SneakyThrows
    private static void writtenWhileClosing(WorkerAnswers answers, BufferedWriter output, HeldDelivery delivery) {
        Thread writing = Thread.ofVirtual().start(() -> answers.written("complete"));
        try {
            assertNotNull(delivery.started().poll(PATIENCE.toSeconds(), TimeUnit.SECONDS));
            closedWhileWriting(answers, output, delivery);
        } finally {
            delivery.released().countDown();
            assertTrue(writing.join(PATIENCE), "Writing did not terminate");
        }
    }

    @SneakyThrows
    private static void closedWhileWriting(WorkerAnswers answers, BufferedWriter output, HeldDelivery delivery) {
        Thread closing = Thread.ofVirtual().uncaughtExceptionHandler((_, failure) -> delivery.failures().add(failure))
            .start(() -> closed(answers, output));
        try {
            assertEquals(Thread.State.WAITING, settled(closing));
        } finally {
            delivery.released().countDown();
            assertTrue(closing.join(PATIENCE), "Closing did not terminate");
        }
    }

    @Test
    @SneakyThrows
    void propagatesOutputFailuresWhileOpen(@TempDir Path directory) {
        try (
            BufferedWriter output = closedOutput(directory.resolve("answers.txt"));
            WorkerAnswers answers = new WorkerAnswers(line -> written(output, line))
        ) {
            assertThrows(IOException.class, () -> answers.written("answer"));
        }
    }

    @SneakyThrows
    private static BufferedWriter closedOutput(Path file) {
        try (BufferedWriter output = Files.newBufferedWriter(file)) {
            return output;
        }
    }

    @SneakyThrows
    private static void written(BufferedWriter output, String line) {
        output.write(line);
        output.newLine();
        output.flush();
    }

    @SneakyThrows
    private static void closed(WorkerAnswers answers, BufferedWriter output) {
        answers.close();
        output.close();
    }

    private static Thread.State settled(Thread thread) {
        Instant deadline = Instant.now().plus(PATIENCE);
        while (thread.getState() != Thread.State.WAITING && thread.isAlive() && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        return thread.getState();
    }

    /*
     * Holds delivery, without replacing what the real lint computes or what the real writer writes.
     * The one interruption shutdown requests is recorded and preserved, but does not release the
     * reply: a lint is allowed to finish its work after cancellation was requested.
     */
    private record HeldDelivery(
        BlockingQueue<Thread> started, CountDownLatch released, List<Throwable> failures
    ) {

        private HeldDelivery() {
            this(new LinkedBlockingQueue<>(), new CountDownLatch(1), new CopyOnWriteArrayList<>());
        }

        void written(WorkerAnswers answers, String line) {
            this.awaited();
            answers.written(line);
        }

        @SneakyThrows
        void awaited() {
            Thread current = Thread.currentThread();
            current.setUncaughtExceptionHandler((_, failure) -> this.failures().add(failure));
            this.started().add(current);
            try {
                assertTrue(this.released().await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
            } catch (InterruptedException _) {
                this.afterInterruption();
            }
        }

        @SneakyThrows
        private void afterInterruption() {
            try {
                assertTrue(this.released().await(PATIENCE.toSeconds(), TimeUnit.SECONDS));
            } finally {
                Thread.currentThread().interrupt();
            }
        }
    }
}
