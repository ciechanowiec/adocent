package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/*
 * How long a run took, written the way a person reads a wait rather than the way a clock counts one.
 */
class ElapsedTest {

    private static final long TWENTY_SECONDS = 20_401;

    private static final long ALMOST_A_MINUTE = 59_949;

    private static final long ONE_AND_A_HALF_SECONDS = 1500;

    private static final long ONE_MINUTE = 60;

    private static final long ONE_MINUTE_TWELVE = 72;

    private static final long THIRTEEN_MINUTES_TWENTY = 800;

    private static final long FIVE = 5;

    @Test
    void writesAWaitShorterThanAMinuteToATenthOfASecond() {
        assertEquals("20.4s", new Elapsed(Duration.ofMillis(TWENTY_SECONDS)).written());
        assertEquals("0.0s", new Elapsed(Duration.ZERO).written());
        assertEquals("59.9s", new Elapsed(Duration.ofMillis(ALMOST_A_MINUTE)).written());
    }

    @Test
    void writesALongerWaitInWholeMinutesAndSeconds() {
        assertEquals("1m 0s", new Elapsed(Duration.ofSeconds(ONE_MINUTE)).written());
        assertEquals("1m 12s", new Elapsed(Duration.ofSeconds(ONE_MINUTE_TWELVE)).written());
        assertEquals("13m 20s", new Elapsed(Duration.ofSeconds(THIRTEEN_MINUTES_TWENTY)).written());
    }

    /*
     * The fraction is written against the root locale rather than the locale of the machine, so a run
     * on a machine whose language separates a fraction with a comma writes the wait the way the rest
     * of the output is written.
     */
    @Test
    void separatesTheFractionWithAPeriodOnEveryMachine() {
        assertTrue(new Elapsed(Duration.ofMillis(ONE_AND_A_HALF_SECONDS)).written().contains("."));
    }

    @Test
    void measuresFromAMomentToNow() {
        Elapsed measured = Elapsed.since(Instant.now().minusSeconds(FIVE));
        assertTrue(measured.measured().toSeconds() >= FIVE, measured.written());
        assertTrue(measured.written().endsWith("s"), measured.written());
    }
}
