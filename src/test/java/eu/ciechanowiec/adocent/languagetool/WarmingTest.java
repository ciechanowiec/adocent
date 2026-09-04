package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

/**
 * A warming that ended is waited for without complaint, one that stated a failure stops the run
 * with the sentence it stated, and one that failed without stating anything is handed back wrapped.
 */
class WarmingTest {

    private static final String STATED = "The warming stated this";

    @Test
    void answersOnceTheWarmingEnded() {
        Warming warming = Warming.started(Thread::onSpinWait, Runnable::run);
        assertDoesNotThrow(warming::awaited);
    }

    @Test
    void stopsTheRunWithTheSentenceTheWarmingStated() {
        Warming warming = Warming.started(WarmingTest::stated, Runnable::run);
        FailedRunException raised = assertThrows(FailedRunException.class, warming::awaited);
        assertEquals(STATED, raised.getMessage());
    }

    @Test
    void handsBackAFailureNothingStatesWrapped() {
        Warming warming = Warming.started(WarmingTest::unstated, Runnable::run);
        assertThrows(CompletionException.class, warming::awaited);
    }

    private static void stated() {
        throw new FailedRunException(STATED);
    }

    private static void unstated() {
        throw new IllegalStateException(STATED);
    }
}
