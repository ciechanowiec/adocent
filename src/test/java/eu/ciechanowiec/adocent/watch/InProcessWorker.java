package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.SafePath;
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
import java.util.concurrent.locks.ReentrantLock;
import lombok.SneakyThrows;

/*
 * The copy of adocent that renders and lints for a preview, run in this process rather than in a
 * container of the runtime image.
 *
 * It is the real worker, reading real requests from a pipe and writing real answers to another, so
 * what crosses the channel is the exchange itself. Only where the worker runs differs from a host
 * run, and where it runs is the business of the container launch the readings of that launch cover.
 */
record InProcessWorker(BufferedWriter requests, BufferedReader answers, Thread worker) implements WorkerChannel {

    private static final Duration PATIENCE = Duration.ofSeconds(2);

    @SneakyThrows
    static InProcessWorker started(SafePath document) {
        Pipe requests = Pipe.open();
        Pipe answers = Pipe.open();
        Thread worker = Thread.ofVirtual().start(() -> served(document, requests.source(), answers.sink()));
        return new InProcessWorker(
            new BufferedWriter(
                new OutputStreamWriter(Channels.newOutputStream(requests.sink()), StandardCharsets.UTF_8)
            ),
            new BufferedReader(
                new InputStreamReader(Channels.newInputStream(answers.source()), StandardCharsets.UTF_8)
            ),
            worker
        );
    }

    @SneakyThrows
    private static void served(SafePath document, Pipe.SourceChannel source, Pipe.SinkChannel sink) {
        try (
            BufferedReader reading = new BufferedReader(
                new InputStreamReader(Channels.newInputStream(source), StandardCharsets.UTF_8)
            );
            BufferedWriter answering = new BufferedWriter(
                new OutputStreamWriter(Channels.newOutputStream(sink), StandardCharsets.UTF_8)
            )
        ) {
            ReentrantLock writing = new ReentrantLock();
            new PreviewWorker(
                document, IsolatedAccount.configured(), PATIENCE, line -> written(answering, writing, line)
            )
                .served(reading);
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

    @Override
    public boolean sent(String line) {
        try {
            this.requests().write(line);
            this.requests().newLine();
            this.requests().flush();
            return true;
        } catch (IOException _) {
            return false;
        }
    }

    @Override
    @SneakyThrows
    public void close() {
        try {
            this.requests().close();
        } catch (IOException _) {
            // A worker whose requests can't be closed is waited for all the same.
        }
        this.worker().join(Duration.ofSeconds(10));
    }
}
