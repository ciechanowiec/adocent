package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * One reading of the archived sources under way or done on the common pool.
 *
 * <p>The pool wraps whatever the reading threw, and a failure adocent states about itself is
 * handed back under the sentence it was stated with, so a run stops with the sentence it would
 * have stopped with had the rule done the reading itself. Anything else stays wrapped, which is
 * how the run reads a throwable nothing states.
 *
 * @param <T>     what the reading answers with
 * @param outcome the reading, as the pool hands it back
 */
record Gathered<T>(CompletableFuture<T> outcome) {

    private static final String UNSTATED = "The archived sources could not be read";

    /**
     * Waits for the reading and gives what it answered with.
     *
     * @return what the reading answered with
     * @throws FailedRunException when the reading stopped the run
     */
    T joined() {
        try {
            return this.outcome().join();
        } catch (CompletionException exception) {
            if (exception.getCause() instanceof FailedRunException failed) {
                throw new FailedRunException(Optional.ofNullable(failed.getMessage()).orElse(UNSTATED), exception);
            }
            throw exception;
        }
    }
}
