package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One piece of work whose failure, whatever it is, becomes an answer rather than the end of the run.
 *
 * <p>The worker serves one update after another for as long as the host keeps the preview, so a
 * document that stops one rendering must not stop the next. The work runs as a task on the calling
 * thread, which is how a run reads a throwable nothing declares, and what stopped it is written the
 * way a diagnostic of a run that didn't finish is written.
 *
 * @param <T>  what the work answers with
 * @param work the work to do
 */
record Attempt<T>(Supplier<T> work) {

    private static final int CAUSE_DEPTH = 16;

    private static final Set<Class<? extends Throwable>> STATED = Set.of(
        FailedRunException.class, UncheckedIOException.class
    );

    /**
     * Does the work, answering with what stopped it when it doesn't finish.
     *
     * @param failed what to answer with, given the diagnostic naming what stopped the work
     * @return what the work answered with, or what the failure was turned into
     */
    T answered(Function<String, T> failed) {
        FutureTask<T> attempt = new FutureTask<>(this.work()::get);
        attempt.run();
        return attempt.state() == Future.State.SUCCESS
            ? attempt.resultNow()
            : failed.apply(reasonOf(attempt.exceptionNow()));
    }

    private static String reasonOf(Throwable stopped) {
        Throwable raised = stopped instanceof CompletionException wrapped
            ? Optional.ofNullable(wrapped.getCause()).orElse(stopped)
            : stopped;
        return STATED.stream().anyMatch(stated -> stated.isInstance(raised))
            ? Optional.ofNullable(raised.getMessage()).orElse(raised.toString())
            : "The run did not finish: %s".formatted(rootOf(raised));
    }

    private static Throwable rootOf(Throwable unexpected) {
        Throwable deepest = unexpected;
        for (int depth = 0; depth < CAUSE_DEPTH; depth += 1) {
            deepest = Optional.ofNullable(deepest.getCause()).orElse(deepest);
        }
        return deepest;
    }
}
