package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;

class AttemptTest {

    private static final String FAILED = "failed: %s";

    @Test
    void answersWithWhatTheWorkAnsweredWhenItFinishes() {
        assertEquals("rendered", new Attempt<>(() -> "rendered").answered(FAILED::formatted));
    }

    @Test
    void answersWithTheSentenceAStatedFailureCarries() {
        assertEquals("failed: The image is missing", new Attempt<>(AttemptTest::stated).answered(FAILED::formatted));
    }

    @Test
    void answersWithTheSentenceAnUnreadableFileCarries() {
        assertEquals(
            "failed: The include is unreadable", new Attempt<>(AttemptTest::unreadable).answered(FAILED::formatted)
        );
    }

    @Test
    void namesTheDeepestCauseOfAFailureNothingStated() {
        String reason = new Attempt<>(AttemptTest::unstated).answered(FAILED::formatted);
        assertTrue(reason.startsWith("failed: The run did not finish"), reason);
        assertTrue(reason.contains("divided by zero"), reason);
    }

    @Test
    void answersWithAnErrorTheWorkRaisedRatherThanEndingTheRun() {
        assertTrue(new Attempt<>(AttemptTest::overflowing).answered(FAILED::formatted).contains("deep document"));
    }

    private static String stated() {
        throw new FailedRunException("The image is missing");
    }

    private static String unreadable() {
        throw new UncheckedIOException("The include is unreadable", new IOException("denied"));
    }

    private static String unstated() {
        throw new IllegalStateException("wrapper", new ArithmeticException("divided by zero"));
    }

    private static String overflowing() {
        throw new StackOverflowError("deep document");
    }
}
