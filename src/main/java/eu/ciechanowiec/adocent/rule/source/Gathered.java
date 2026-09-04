package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/**
 * One reading under way or done on the common pool.
 *
 * <p>The pool wraps whatever the reading threw, and a failure adocent states about itself is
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

    private final CompletableFuture<T> outcome;

    private final String unstated;

    private Gathered(CompletableFuture<T> outcome, String unstated) {
        this.outcome = outcome;
        this.unstated = unstated;
    }

    /**
     * Starts one reading on the common pool.
     *
     * @param <T>       what the reading answers with
     * @param gathering the reading to make
     * @param unstated  the sentence a failure that states none is handed back under
     * @return the reading, under way
     */
    public static <T> Gathered<T> started(Supplier<T> gathering, String unstated) {
        return new Gathered<>(CompletableFuture.supplyAsync(gathering), unstated);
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
