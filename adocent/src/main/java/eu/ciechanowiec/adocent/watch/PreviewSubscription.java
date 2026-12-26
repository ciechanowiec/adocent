package eu.ciechanowiec.adocent.watch;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The states one open preview is sent.
 *
 * <p>Every state is the whole state, so the subscription holds the newest one alone: a state that
 * arrives while another waits to be sent replaces it rather than queueing behind it.
 */
final class PreviewSubscription implements AutoCloseable {

    private final BlockingQueue<PreviewState> waiting;

    private final Consumer<PreviewSubscription> ended;

    /**
     * Opens a subscription.
     *
     * @param ended what is told when the subscription is closed
     */
    PreviewSubscription(Consumer<PreviewSubscription> ended) {
        this.waiting = new LinkedBlockingQueue<>();
        this.ended = ended;
    }

    /**
     * Puts a state up for sending, in place of any state still waiting.
     *
     * @param state the state to send
     */
    void replaced(PreviewState state) {
        this.waiting.clear();
        this.waiting.add(state);
    }

    /**
     * Waits for the next state to send.
     *
     * @param patience how long to wait
     * @return the next state, or nothing when none arrived in time
     */
    Optional<PreviewState> next(Duration patience) {
        try {
            return Optional.ofNullable(this.waiting.poll(patience.toMillis(), TimeUnit.MILLISECONDS));
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    @Override
    public void close() {
        this.ended.accept(this);
    }
}
