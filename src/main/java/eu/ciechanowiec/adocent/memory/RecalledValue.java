package eu.ciechanowiec.adocent.memory;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * One value of a memory, read by the first caller and handed to every caller after it.
 *
 * <p>The callers that arrive while the value is read wait for that read rather than starting one of
 * their own.
 *
 * @param <V> the value
 */
final class RecalledValue<V> {

    private final Lock lock;

    private final AtomicReference<Optional<V>> read;

    /**
     * Creates a value not read yet.
     */
    RecalledValue() {
        this.lock = new ReentrantLock();
        this.read = new AtomicReference<>(Optional.empty());
    }

    /**
     * Gives the value, reading it when it has not been read.
     *
     * @param reading what reads the value
     * @return the value
     */
    V value(Supplier<? extends V> reading) {
        this.lock.lock();
        try {
            Optional<V> known = Objects.requireNonNull(this.read.get());
            if (known.isPresent()) {
                return known.get();
            }
            V value = reading.get();
            this.read.set(Optional.of(value));
            return value;
        } finally {
            this.lock.unlock();
        }
    }
}
