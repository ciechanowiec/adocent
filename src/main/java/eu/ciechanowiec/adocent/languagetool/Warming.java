package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/**
 * One warming of the engines of a language, under way or done.
 *
 * <p>A failure the warming stated about itself is handed back under the sentence it was stated
 * with, so that a run stops with the sentence it would have stopped with had the reading warmed the
 * engine itself. Anything else stays wrapped, which is how the run reads a throwable nothing states.
 * This mirrors the reading of a gathered outcome in the source rules, which cannot be reached from
 * here without the two packages depending on each other.
 */
final class Warming {

    private static final String UNSTATED = "LanguageTool could not be warmed";

    private final CompletableFuture<Void> outcome;

    private Warming(CompletableFuture<Void> outcome) {
        this.outcome = outcome;
    }

    /**
     * Starts one warming on an executor.
     *
     * @param warming  what warms the engines
     * @param executor where the warming runs
     * @return the warming, under way
     */
    static Warming started(Runnable warming, Executor executor) {
        return new Warming(CompletableFuture.runAsync(warming, executor));
    }

    /**
     * Waits for the warming to end.
     *
     * @throws FailedRunException when the warming stopped the run
     */
    void awaited() {
        try {
            this.outcome.join();
        } catch (CompletionException exception) {
            if (exception.getCause() instanceof FailedRunException failed) {
                throw new FailedRunException(
                    Optional.ofNullable(failed.getMessage()).orElse(UNSTATED), exception
                );
            }
            throw exception;
        }
    }
}
