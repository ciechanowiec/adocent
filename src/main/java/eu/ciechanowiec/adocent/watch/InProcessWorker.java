package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.report.Console;
import eu.ciechanowiec.adocent.worker.PreviewWorker;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.channels.Channels;
import java.nio.channels.Pipe;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.SneakyThrows;

/**
 * The connection to the worker that renders and lints for a preview, run in this process.
 *
 * <p>The worker reads its requests from one pipe and writes its answers to another, one line each, so
 * what crosses the connection is the same exchange whichever side of it reads. The pipes are those
 * of the operating system rather than of the threads that use them, because the host writes its
 * requests from threads that end long before the worker reads what they wrote.
 *
 * <p>The answers are written from the thread that renders and from the threads that lint, one whole
 * line at a time. A failure that stops the worker is reported where the run reports its diagnostics,
 * and its answers end, which is how the host learns that the worker stopped.
 *
 * <p>Closing the connection closes the requests, which ends the worker once it has answered the
 * request in hand. A worker that has not ended once it has had its time to end is interrupted, which
 * ends a write the host is no longer reading.
 */
public final class InProcessWorker implements WorkerChannel {

    private static final Duration PATIENCE = Duration.ofSeconds(10);

    private static final String NAME = "adocent-preview-worker";

    private final BufferedWriter requests;

    private final BufferedReader answers;

    private final Thread worker;

    private InProcessWorker(BufferedWriter requests, BufferedReader answers, Thread worker) {
        this.requests = requests;
        this.answers = answers;
        this.worker = worker;
    }

    /**
     * Starts the worker.
     *
     * @param document the document to render and lint
     * @param account  the account whose Git the worker asks about the document
     * @param patience how long the worker waits for the files to reach the states a request names
     * @param console  where a failure that stops the worker is reported
     * @return the connection to the started worker
     * @throws FailedRunException when the pipes can't be opened
     */
    public static InProcessWorker started(SafePath document, HostAccount account, Duration patience, Console console) {
        Pipe requests = opened();
        Pipe answers = opened();
        Thread.UncaughtExceptionHandler reporting
            = (_, failure) -> console.report("The preview worker stopped: %s".formatted(sentenceOf(failure)));
        Function<Consumer<String>, PreviewWorker> worker = answering -> new PreviewWorker(
            document, account, patience, answering
        );
        Thread serving = Thread.ofVirtual().name(NAME).uncaughtExceptionHandler(reporting)
            .start(() -> served(worker, requests, answers));
        return new InProcessWorker(
            new BufferedWriter(
                new OutputStreamWriter(Channels.newOutputStream(requests.sink()), StandardCharsets.UTF_8)
            ),
            new BufferedReader(
                new InputStreamReader(Channels.newInputStream(answers.source()), StandardCharsets.UTF_8)
            ),
            serving
        );
    }

    @Override
    public boolean sent(String line) {
        try {
            this.requests.write(line);
            this.requests.newLine();
            this.requests.flush();
            return true;
        } catch (IOException _) {
            return false;
        }
    }

    @Override
    public BufferedReader answers() {
        return this.answers;
    }

    @Override
    public void close() {
        try {
            this.requests.close();
        } catch (IOException _) {
            // A worker whose requests can't be closed is interrupted below like one that doesn't end in time.
        }
        try {
            this.worker.join(PATIENCE);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        } finally {
            this.worker.interrupt();
        }
    }

    private static Pipe opened() {
        try {
            return Pipe.open();
        } catch (IOException exception) {
            throw new FailedRunException("The preview worker could not be connected", exception);
        }
    }

    /*
     * The streams are opened by the thread that closes them, so the worker ends with its answers closed
     * however it ends, and the answers ending is what tells the host the worker stopped. Whatever
     * stopped it then reaches the handler of its thread, which reports it.
     */
    @SneakyThrows
    private static void served(Function<Consumer<String>, PreviewWorker> worker, Pipe requests, Pipe answers) {
        try (
            BufferedReader reading = new BufferedReader(
                new InputStreamReader(Channels.newInputStream(requests.source()), StandardCharsets.UTF_8)
            );
            BufferedWriter answering = new BufferedWriter(
                new OutputStreamWriter(Channels.newOutputStream(answers.sink()), StandardCharsets.UTF_8)
            )
        ) {
            ReentrantLock writing = new ReentrantLock();
            worker.apply(line -> written(answering, writing, line)).served(reading);
        }
    }

    private static void written(BufferedWriter answering, ReentrantLock writing, String line) {
        writing.lock();
        try {
            answering.write(line);
            answering.newLine();
            answering.flush();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            writing.unlock();
        }
    }

    private static String sentenceOf(Throwable failure) {
        return Optional.ofNullable(failure.getMessage()).orElse(failure.getClass().getSimpleName());
    }
}
