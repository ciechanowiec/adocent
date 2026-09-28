package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * One reading under way or done on a thread of its own.
 *
 * <p>The reading starts at once rather than queued on the common pool, because the rules are
 * reading the document on every thread of that pool by the time it is asked for, and a reading that
 * waited for them would begin when they end. Its own parallel work still runs on the pool.
 *
 * <p>The future wraps whatever the reading threw, and a failure adocent states about itself is
 * handed back under the sentence it was stated with, so a run stops with the sentence it would
 * have stopped with had the rule done the reading itself. Anything else stays wrapped, which is
 * how the run reads a throwable nothing states.
 *
 * <p>The reading of the archived sources and the reading LanguageTool makes of the document are
 * both gathered this way, so the type is reached from outside the group as well as from within it.
 * The reading is started here rather than handed in, so that what is under way is reached by
 * nothing but the one that waits for it.
 *
 * @param <T> what the reading answers with
 */
public final class Gathered<T> {

    /*
     * A daemon, so that a reading outliving a run that stopped holds no process open for the rest
     * of it.
     */
    private static final Executor OWN_THREAD = task -> Thread.ofPlatform()
        .name("adocent-gathering")
        .daemon(true)
        .start(task);

    private final CompletableFuture<T> outcome;

    private final String unstated;

    private Gathered(CompletableFuture<T> outcome, String unstated) {
        this.outcome = outcome;
        this.unstated = unstated;
    }

    /**
     * Starts one reading on a thread of its own.
     *
     * @param <T>       what the reading answers with
     * @param gathering the reading to make
     * @param unstated  the sentence a failure that states none is handed back under
     * @return the reading, under way
     */
    public static <T> Gathered<T> started(Supplier<T> gathering, String unstated) {
        return new Gathered<>(CompletableFuture.supplyAsync(gathering, OWN_THREAD), unstated);
    }

    /**
     * Waits for the reading and gives what it answered with.
     *
     * @return what the reading answered with
     * @throws FailedRunException when the reading stopped the run
     */
    public T joined() {
        try {
            return this.outcome.join();
        } catch (CompletionException exception) {
            if (exception.getCause() instanceof FailedRunException failed) {
                throw new FailedRunException(
                    Optional.ofNullable(failed.getMessage()).orElse(this.unstated), exception
                );
            }
            throw exception;
        }
    }
}
