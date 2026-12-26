package eu.ciechanowiec.adocent.host;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * One reading under way or done on a virtual thread of its own.
 *
 * <p>The reading starts at once rather than queued on the common pool, because the rules are
 * reading the document on every thread of that pool by the time it is asked for, and a reading that
 * waited for them would begin when they end. Its own parallel work still runs on the pool. A virtual
 * thread is a daemon, so a reading outliving a run that stopped holds no process open for the rest
 * of it.
 *
 * <p>The thread leaves behind either what the reading answered with or whatever it threw, and the
 * one waiting for it reads that once the thread has ended. A failure adocent states about itself is
 * handed back under the sentence it was stated with, so a run stops with the sentence it would have
 * stopped with had the one waiting done the reading itself. Anything else is handed back as the cause of a
 * {@link CompletionException}, which is how the run reads a throwable nothing states.
 *
 * <p>The source rules gather the archived sources this way, a lint gathers the reading LanguageTool
 * makes of the document, and LanguageTool warms the engines of a language ahead of the reading that
 * needs them. The type sits beside the failure it hands back, where every one of those packages
 * reaches it. The reading is started here rather than handed in, so that what is under way is reached
 * by nothing but the one that waits for it.
 *
 * @param <T> what the reading answers with
 */
public final class Gathered<T> {

    private static final String NAME = "adocent-gathering";

    private final Thread reader;

    private final AtomicReference<Optional<T>> answer;

    private final AtomicReference<Optional<Throwable>> failure;

    private final String unstated;

    private Gathered(
        Thread reader, AtomicReference<Optional<T>> answer, AtomicReference<Optional<Throwable>> failure,
        String unstated
    ) {
        this.reader = reader;
        this.answer = answer;
        this.failure = failure;
        this.unstated = unstated;
    }

    /**
     * Starts one reading on a virtual thread of its own.
     *
     * @param <T>       what the reading answers with
     * @param gathering the reading to make
     * @param unstated  the sentence a failure that states none is handed back under
     * @return the reading, under way
     */
    public static <T> Gathered<T> started(Supplier<T> gathering, String unstated) {
        AtomicReference<Optional<T>> answer = new AtomicReference<>(Optional.empty());
        AtomicReference<Optional<Throwable>> failure = new AtomicReference<>(Optional.empty());
        Thread reader = Thread.ofVirtual()
            .name(NAME)
            .uncaughtExceptionHandler((_, thrown) -> failure.set(Optional.of(thrown)))
            .start(() -> answer.set(Optional.of(gathering.get())));
        return new Gathered<>(reader, answer, failure, unstated);
    }

    /**
     * Waits for the reading and gives what it answered with.
     *
     * @return what the reading answered with
     * @throws CompletionException when the reading stopped on anything else, which is its cause
     * @throws FailedRunException  when the reading stopped the run with a failure it stated
     */
    public T joined() {
        ended(this.reader);
        Objects.requireNonNull(this.failure.get()).ifPresent(this::handBack);
        return Objects.requireNonNull(this.answer.get()).orElseThrow();
    }

    /*
     * A throwable that reached the end of the reading's thread already wraps what stopped it when it
     * is a CompletionException, as one handed back by a reading this reading waited for is.
     */
    private void handBack(Throwable thrown) {
        if (thrown instanceof FailedRunException failed) {
            throw new FailedRunException(Optional.ofNullable(failed.getMessage()).orElse(this.unstated), failed);
        }
        throw thrown instanceof CompletionException wrapped ? wrapped : new CompletionException(thrown);
    }

    /*
     * The wait goes on through an interruption, as the wait for anything the run cannot go on
     * without does, and the interruption is kept for whatever asks about it next. A rule waiting on a
     * thread of the common pool waits as a blocker the pool knows of, so the pool can run its other
     * work on a thread standing in for the one that waits.
     */
    private static void ended(Thread reader) {
        ThreadEnd ending = new ThreadEnd(reader);
        boolean interrupted = false;
        while (!ending.isReleasable()) {
            try {
                ForkJoinPool.managedBlock(ending);
            } catch (InterruptedException _) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /*
     * The end of the thread, as a blocker of the common pool.
     */
    private record ThreadEnd(Thread awaited) implements ForkJoinPool.ManagedBlocker {

        @Override
        public boolean block() throws InterruptedException {
            this.awaited().join();
            return true;
        }

        @Override
        public boolean isReleasable() {
            return !this.awaited().isAlive();
        }
    }
}
