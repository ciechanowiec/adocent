package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.preview.UpdateRequest;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
 * <p>The lints run on a thread of their own, so the next update renders while the last one is
 * linted.
 */
final class LintTurns implements AutoCloseable {

    private static final String NAME = "adocent-lint";

    private final Consumer<UpdateRequest> lint;

    private final AtomicReference<Optional<UpdateRequest>> waiting;

    private final ExecutorService turns;

    /**
     * Creates the turns.
     *
     * @param lint what lints one rendered state
     */
    LintTurns(Consumer<UpdateRequest> lint) {
        this.lint = lint;
        this.waiting = new AtomicReference<>(Optional.empty());
        this.turns = Executors.newSingleThreadExecutor(Thread.ofVirtual().name(NAME).factory());
    }

    /**
     * Puts a rendered state up for linting, in place of any state still waiting.
     *
     * @param rendered the request whose state rendered
     */
    void offer(UpdateRequest rendered) {
        this.waiting.set(Optional.of(rendered));
        this.turns.execute(this::taken);
    }

    /*
     * The lint running when the worker stops is abandoned rather than awaited, because nobody is left
     * to read its findings.
     */
    @Override
    public void close() {
        this.turns.shutdownNow();
    }

    private void taken() {
        this.waiting.getAndSet(Optional.empty()).ifPresent(this.lint);
    }
}
