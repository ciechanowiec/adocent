package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ForkJoinPool;
import org.junit.jupiter.api.Test;

/**
 * A reading answers with what it read, as often as it is asked. One that stated a failure stops the
 * run with the sentence it stated, and one that failed without stating anything is handed back
 * wrapped, once only when it was wrapped already.
 * An interruption does not cut the wait short and is kept for whatever asks about it next.
 */
class GatheredTest {

    private static final String STATED = "The reading stated this";

    private static final String UNSTATED = "The reading could not be made";

    @Test
    void answersWithWhatTheReadingReadEveryTimeItIsAsked() {
        Gathered<String> gathered = Gathered.started(() -> STATED, UNSTATED);
        assertEquals(List.of(STATED, STATED), List.of(gathered.joined(), gathered.joined()));
    }

    @Test
    void stopsTheRunWithTheSentenceTheReadingStated() {
        Gathered<String> gathered = Gathered.started(GatheredTest::stated, UNSTATED);
        FailedRunException raised = assertThrows(FailedRunException.class, gathered::joined);
        assertEquals(STATED, raised.getMessage());
    }

    @Test
    void handsBackAFailureNothingStatesWrapped() {
        Gathered<String> gathered = Gathered.started(GatheredTest::unstated, UNSTATED);
        CompletionException raised = assertThrows(CompletionException.class, gathered::joined);
        assertInstanceOf(IllegalStateException.class, raised.getCause());
    }

    @Test
    void handsBackAFailureWrappedAlreadyAsItIs() {
        CompletionException wrapped = new CompletionException(new IllegalStateException(STATED));
        Gathered<String> gathered = Gathered.started(
            () -> {
                throw wrapped;
            }, UNSTATED
        );
        assertSame(wrapped, assertThrows(CompletionException.class, gathered::joined));
    }

    @Test
    void waitsThroughAnInterruptionAndKeepsIt() {
        Gathered<String> gathered = Gathered.started(() -> STATED, UNSTATED);
        Thread.currentThread().interrupt();
        String answer = gathered.joined();
        assertTrue(Thread.interrupted());
        assertEquals(STATED, answer);
    }

    @Test
    void answersARuleWaitingOnAThreadOfTheCommonPool() {
        Gathered<String> gathered = Gathered.started(() -> STATED, UNSTATED);
        try (ForkJoinPool common = ForkJoinPool.commonPool()) {
            assertEquals(STATED, common.submit(gathered::joined).join());
        }
    }

    private static String stated() {
        throw new FailedRunException(STATED);
    }

    private static String unstated() {
        throw new IllegalStateException(STATED);
    }
}
