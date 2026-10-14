package eu.ciechanowiec.adocent.memory;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

/**
 * Values read once and kept for the keys asked about most recently.
 *
 * <p>A value is read at most once while it is kept, however many callers ask for it at the same time,
 * and callers asking about other keys are not held back while it is read. When more keys are kept than
 * the memory holds, the one asked about least recently is forgotten and read again on its next call.
 * A read that fails is not kept, so the next call reads again.
 *
 * @param <K> the key a value is read for
 * @param <V> the value read
 */
public final class BoundedMemory<K, V> {

    /*
     * A lint run reads one document together with a reading of it for each language its paragraphs
     * are written in, so a run asks about a handful of documents. The rest of the room holds the
     * states a preview linted last, which the next state mostly repeats.
     */
    private static final int DOCUMENTS = 16;

    private final int capacity;

    private final Lock lock;

    private final Map<K, RecalledValue<V>> kept;

    /**
     * Creates an empty memory.
     *
     * @param capacity how many keys the memory keeps at most
     * @throws IllegalArgumentException when the capacity is not positive
     */
    public BoundedMemory(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("A memory keeps at least one key, not %d".formatted(capacity));
        }
        this.capacity = capacity;
        this.lock = new ReentrantLock();
        this.kept = new LinkedHashMap<>(capacity, 1, true);
    }

    /**
     * Creates an empty memory holding the documents a lint run reads.
     *
     * @param <K> the key a value is read for, which names one document
     * @param <V> the value read
     * @return the memory
     */
    public static <K, V> BoundedMemory<K, V> ofDocuments() {
        return new BoundedMemory<>(DOCUMENTS);
    }

    /**
     * Gives the value kept for a key, reading and keeping it when none is kept.
     *
     * @param key     the key
     * @param reading what reads the value of the key
     * @return the value of the key
     */
    public V recalled(K key, Function<? super K, ? extends V> reading) {
        return this.entry(key).value(() -> reading.apply(key));
    }

    private RecalledValue<V> entry(K key) {
        this.lock.lock();
        try {
            RecalledValue<V> entry = this.kept.computeIfAbsent(key, _ -> new RecalledValue<>());
            if (this.kept.size() > this.capacity) {
                Iterator<K> eldest = this.kept.keySet().iterator();
                eldest.next();
                eldest.remove();
            }
            return entry;
        } finally {
            this.lock.unlock();
        }
    }
}
