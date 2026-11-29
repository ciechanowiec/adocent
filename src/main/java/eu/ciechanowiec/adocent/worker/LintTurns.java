package eu.ciechanowiec.adocent.worker;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * The lints of rendered states, taken one at a time and newest first.
 *
 * <p>A lint takes far longer than a rendering, so the states the host renders while one lint runs
 * outnumber the lints that could follow it. Only the newest of them is worth linting, because the
 * host shows the findings of the newest rendering alone. Each rendered state therefore replaces the
 * one waiting before it, and the lint running when it arrives runs to its end, since a lint has no
 * point at which it can be stopped.
 *
 * <p>The lints run on virtual threads of their own, one at a time, so the next update renders
 * while the last one is linted.
 *
 * @param <T> what a rendered state is put up for linting as
 */
final class LintTurns<T> implements AutoCloseable {

    private static final String NAME = "adocent-lint";

    private final Consumer<T> lint;

    private final AtomicReference<Optional<T>> waiting;

    private final Semaphore turn;

    private final ExecutorService turns;

    /**
     * Creates the turns.
     *
     * @param lint what lints one rendered state
     */
    LintTurns(Consumer<T> lint) {
        this.lint = lint;
        this.waiting = new AtomicReference<>(Optional.empty());
        this.turn = new Semaphore(1);
        this.turns = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name(NAME).factory());
    }

    /**
     * Puts a rendered state up for linting, in place of any state still waiting.
     *
     * @param rendered the state that rendered
     */
    void offer(T rendered) {
        this.waiting.set(Optional.of(rendered));
        this.turns.execute(this::taken);
    }

    /*
     * The lint running when the worker stops is abandoned rather than awaited, because nobody is left
     * to read its findings, and so is every turn still waiting for it.
     */
    @Override
    public void close() {
        this.turns.shutdownNow();
    }

    /*
     * Each offer is taken on a virtual thread of its own, and one turn at a time takes the newest
     * state waiting, so a turn that finds the state already taken has nothing left to lint.
     */
    private void taken() {
        try {
            this.turn.acquire();
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return;
        }
        try {
            this.waiting.getAndSet(Optional.empty()).ifPresent(this.lint);
        } finally {
            this.turn.release();
        }
    }
}
