package eu.ciechanowiec.adocent.watch;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.UnaryOperator;

/**
 * The states sent to every open preview, newest first.
 *
 * <p>Every state is the whole state, so an open preview that falls behind needs only the newest one:
 * a state waiting to be sent is replaced by the next rather than queued behind it. A preview that
 * opens is sent the newest state at once.
 */
final class PreviewEvents {

    private final AtomicReference<PreviewState> latest;

    private final List<PreviewSubscription> subscribers;

    private final ReentrantLock changing;

    /**
     * Starts the events at a first state.
     *
     * @param first the state an open preview is sent before anything changes
     */
    PreviewEvents(PreviewState first) {
        this.latest = new AtomicReference<>(first);
        this.subscribers = new CopyOnWriteArrayList<>();
        this.changing = new ReentrantLock();
    }

    /**
     * Gives the newest state.
     *
     * @return the state every open preview is told about last
     */
    PreviewState latest() {
        return Objects.requireNonNull(this.latest.get());
    }

    /**
     * Changes the state and sends the changed state to every open preview.
     *
     * <p>Changes made on different threads are applied one at a time, and each is sent before the
     * next is applied, so no preview is ever sent a state older than one it was sent before.
     *
     * @param change the change to apply to the newest state
     * @return the changed state
     */
    PreviewState changed(UnaryOperator<PreviewState> change) {
        this.changing.lock();
        try {
            PreviewState state = change.apply(this.latest());
            this.latest.set(state);
            this.subscribers.forEach(subscriber -> subscriber.replaced(state));
            return state;
        } finally {
            this.changing.unlock();
        }
    }

    /**
     * Opens the events for one preview.
     *
     * @return the subscription, which hands out the newest state first
     */
    PreviewSubscription subscribed() {
        this.changing.lock();
        try {
            PreviewSubscription subscription = new PreviewSubscription(this.subscribers::remove);
            subscription.replaced(this.latest());
            this.subscribers.add(subscription);
            return subscription;
        } finally {
            this.changing.unlock();
        }
    }
}
