package eu.ciechanowiec.adocent.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

class BoundedMemoryTest {

    private static final String FIRST = "first";

    private static final String SECOND = "second";

    private static final String THIRD = "third";

    private static final int CALLERS = 16;

    @Test
    void readsAKeptKeyOnce() {
        BoundedMemory<String, Integer> memory = new BoundedMemory<>(2);
        AtomicInteger reads = new AtomicInteger();
        List<Integer> values = IntStream.range(0, 3)
            .mapToObj(_ -> memory.recalled(FIRST, key -> reads.incrementAndGet() + key.length()))
            .toList();
        assertEquals(List.of(6, 6, 6), values);
        assertEquals(1, reads.get());
    }

    @Test
    void forgetsTheKeyAskedAboutLeastRecently() {
        BoundedMemory<String, String> memory = new BoundedMemory<>(2);
        AtomicInteger reads = new AtomicInteger();
        List.of(FIRST, SECOND, FIRST, THIRD, FIRST).forEach(key -> memory.recalled(key, read -> counted(read, reads)));
        assertEquals(3, reads.get());
        memory.recalled(SECOND, read -> counted(read, reads));
        assertEquals(4, reads.get());
    }

    @Test
    void keepsOneKeyAtTheSmallestCapacity() {
        BoundedMemory<String, String> memory = new BoundedMemory<>(1);
        AtomicInteger reads = new AtomicInteger();
        List.of(FIRST, FIRST, SECOND, SECOND, FIRST).forEach(key -> memory.recalled(key, read -> counted(read, reads)));
        assertEquals(3, reads.get());
    }

    @Test
    void readsAgainAfterAFailedRead() {
        BoundedMemory<String, String> memory = new BoundedMemory<>(2);
        assertThrows(IllegalStateException.class, () -> memory.recalled(FIRST, BoundedMemoryTest::failed));
        assertEquals(SECOND, memory.recalled(FIRST, _ -> SECOND));
    }

    @Test
    void refusesACapacityBelowOne() {
        assertThrows(IllegalArgumentException.class, () -> new BoundedMemory<>(0));
        assertThrows(IllegalArgumentException.class, () -> new BoundedMemory<>(-1));
    }

    @Test
    @SneakyThrows
    void readsOnceForCallersAskingTogether() {
        BoundedMemory<String, String> memory = new BoundedMemory<>(2);
        AtomicInteger reads = new AtomicInteger();
        CountDownLatch started = new CountDownLatch(1);
        try (ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> answers = IntStream.range(0, CALLERS)
                .mapToObj(_ -> callers.submit(() -> recalledOnceStarted(memory, started, reads)))
                .toList();
            started.countDown();
            for (Future<String> answer : answers) {
                assertEquals(FIRST, answer.get());
            }
        }
        assertEquals(1, reads.get());
    }

    @SneakyThrows
    private static String recalledOnceStarted(
        BoundedMemory<String, String> memory, CountDownLatch started, AtomicInteger reads
    ) {
        started.await();
        return memory.recalled(FIRST, read -> counted(read, reads));
    }

    private static String failed(String key) {
        throw new IllegalStateException(key);
    }

    private static String counted(String key, AtomicInteger reads) {
        reads.incrementAndGet();
        return key;
    }
}
