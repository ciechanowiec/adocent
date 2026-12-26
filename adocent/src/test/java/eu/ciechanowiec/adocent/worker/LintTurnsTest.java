package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.preview.FileDigests;
import eu.ciechanowiec.adocent.preview.UpdateRequest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

class LintTurnsTest {

    private static final long WAIT_SECONDS = 10;

    /*
     * Three states arrive while the first is linted. The lint that follows is of the newest of them,
     * and the two it replaced are never linted, which the second lint ending with the newest proves:
     * a turn taken for a replaced state would have ended the wait with that state instead.
     */
    @Test
    @SneakyThrows
    void lintsTheNewestStateWaitingOnceTheRunningLintEnds() {
        HeldLint held = new HeldLint();
        try (LintTurns<UpdateRequest> turns = new LintTurns<>(held::linted)) {
            turns.offer(request(1));
            assertTrue(held.running().await(WAIT_SECONDS, TimeUnit.SECONDS));
            turns.offer(request(2));
            turns.offer(request(3));
            turns.offer(request(4));
            held.released().countDown();
            assertTrue(held.done().await(WAIT_SECONDS, TimeUnit.SECONDS));
        }
        assertEquals(List.of(1L, 4L), held.linted());
    }

    private static UpdateRequest request(long update) {
        return new UpdateRequest(update, FileDigests.of(Map.of()));
    }

    /*
     * A lint that records which state it was handed and holds the first one until it is released.
     */
    private record HeldLint(List<Long> linted, CountDownLatch running, CountDownLatch released, CountDownLatch done) {

        private HeldLint() {
            this(new CopyOnWriteArrayList<>(), new CountDownLatch(1), new CountDownLatch(1), new CountDownLatch(2));
        }

        @SneakyThrows
        void linted(UpdateRequest request) {
            this.linted().add(request.update());
            this.running().countDown();
            assertTrue(this.released().await(WAIT_SECONDS, TimeUnit.SECONDS));
            this.done().countDown();
        }
    }
}
