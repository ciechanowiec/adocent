package eu.ciechanowiec.adocent.rule.source.extraction;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The readings of archived sources a run remembers, so a source quoted by several documents is read
 * once.
 *
 * <p>A reading of a workbook holds the place of every cell with text, which is the one reading whose
 * size grows with the source. The readings remembered hold at most a fixed number of such cells
 * together, and the reading asked for least recently is forgotten first once they would hold more.
 * The reading just made is always kept, and a forgotten reading is made again when it is asked for,
 * as the same reading, so forgetting one changes no answer.
 */
final class ReadingMemo {

    private static final int INITIAL = 16;

    private static final float LOAD = 0.75F;

    private final long capacity;

    private final Map<ArchiveState, ReadText> readings;

    private final AtomicLong held;

    private final Lock lock;

    /**
     * Opens an empty memory.
     *
     * @param capacity the most cells the remembered readings hold together
     */
    ReadingMemo(long capacity) {
        this.capacity = capacity;
        this.readings = new LinkedHashMap<>(INITIAL, LOAD, true);
        this.held = new AtomicLong();
        this.lock = new ReentrantLock();
    }

    /**
     * Recalls the reading of a source, making it the one asked for most recently.
     *
     * @param state the identity of the source
     * @return the reading, absent when none is remembered
     */
    Optional<ReadText> recalled(ArchiveState state) {
        this.lock.lock();
        try {
            return Optional.ofNullable(this.readings.get(state));
        } finally {
            this.lock.unlock();
        }
    }

    /**
     * Remembers the reading of a source, unless another thread remembered one first.
     *
     * @param state the identity of the source
     * @param read  the reading made
     * @return the reading remembered for the source
     */
    ReadText kept(ArchiveState state, ReadText read) {
        this.lock.lock();
        try {
            Optional<ReadText> first = Optional.ofNullable(this.readings.putIfAbsent(state, read));
            if (first.isEmpty()) {
                this.held.addAndGet(weight(read));
                this.forgotten();
            }
            return first.orElse(read);
        } finally {
            this.lock.unlock();
        }
    }

    /*
     * The readings asked for least recently are forgotten until the rest fit, keeping at least the
     * reading asked for last.
     */
    private void forgotten() {
        Iterator<ReadText> eldest = this.readings.values().iterator();
        while (this.held.get() > this.capacity && this.readings.size() > 1) {
            this.held.addAndGet(-weight(eldest.next()));
            eldest.remove();
        }
    }

    private static long weight(ReadText read) {
        return read.cells().map(cells -> cells.table().size()).orElse(0);
    }
}
