package eu.ciechanowiec.adocent.worker;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * The answers a worker may write while it serves requests.
 *
 * <p>Checking whether an answer is still wanted and writing it share the lock with closing. Closing
 * therefore waits for a write already admitted, but never for a lint still computing its answer.
 * Once closed, even a lint that outlives interruption can no longer reach the output. The caller
 * may then close that output without racing a writer.
 */
final class WorkerAnswers implements AutoCloseable {

    private final AtomicReference<Optional<Consumer<String>>> output;

    private final ReentrantLock writing;

    /**
     * Opens the worker's answers.
     *
     * @param output where each complete answer is written
     */
    WorkerAnswers(Consumer<String> output) {
        this.output = new AtomicReference<>(Optional.of(output));
        this.writing = new ReentrantLock();
    }

    /**
     * Writes an answer unless the worker has stopped serving requests.
     *
     * @param line the complete answer
     */
    void written(String line) {
        this.writing.lock();
        try {
            Objects.requireNonNull(this.output.get()).ifPresent(destination -> destination.accept(line));
        } finally {
            this.writing.unlock();
        }
    }

    @Override
    public void close() {
        this.writing.lock();
        try {
            this.output.set(Optional.empty());
        } finally {
            this.writing.unlock();
        }
    }
}
