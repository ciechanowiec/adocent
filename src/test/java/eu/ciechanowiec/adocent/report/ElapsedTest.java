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

    private static final long LAST_TENTH_OF_A_MINUTE = 59_999;

    private static final long SEVENTEEN_POINT_SEVEN_FIVE = 17_750;

    private static final long LAST_SECOND_OF_AN_HOUR = 3599;

    private static final long ONE_HOUR = 1;

    private static final long TWO_HOURS_FIVE = 125;

    private static final long LAST_MINUTE_OF_A_DAY = 1439;

    private static final long ONE_DAY = 1;

    private static final long REPORTED_WATCH_MINUTES = 3126;

    private static final long REPORTED_WATCH_SECONDS = 4;

    private static final long FORTY_DAYS_SIX = 966;

    private static final long HALF_A_SECOND = 500;

    @Test
    void writesAWaitShorterThanAMinuteToATenthOfASecond() {
        assertEquals("20.4s", new Elapsed(Duration.ofMillis(TWENTY_SECONDS)).written());
        assertEquals("0.0s", new Elapsed(Duration.ZERO).written());
        assertEquals("59.9s", new Elapsed(Duration.ofMillis(ALMOST_A_MINUTE)).written());
    }

    /*
     * A tenth that rounds up would write a wait just short of a minute as sixty seconds, a reading the
     * minute form exists to replace.
     */
    @Test
    void cutsTheTenthRatherThanRoundingIt() {
        assertEquals("59.9s", new Elapsed(Duration.ofMillis(LAST_TENTH_OF_A_MINUTE)).written());
        assertEquals("17.7s", new Elapsed(Duration.ofMillis(SEVENTEEN_POINT_SEVEN_FIVE)).written());
    }

    @Test
    void writesALongerWaitInWholeMinutesAndSeconds() {
        assertEquals("1m 0s", new Elapsed(Duration.ofSeconds(ONE_MINUTE)).written());
        assertEquals("1m 12s", new Elapsed(Duration.ofSeconds(ONE_MINUTE_TWELVE)).written());
        assertEquals("13m 20s", new Elapsed(Duration.ofSeconds(THIRTEEN_MINUTES_TWENTY)).written());
        assertEquals("59m 59s", new Elapsed(Duration.ofSeconds(LAST_SECOND_OF_AN_HOUR)).written());
    }

    @Test
    void writesAWaitOfAnHourOrMoreInHoursAndMinutes() {
        assertEquals("1h 0m", new Elapsed(Duration.ofHours(ONE_HOUR)).written());
        assertEquals("2h 5m", new Elapsed(Duration.ofMinutes(TWO_HOURS_FIVE).plusSeconds(FIVE)).written());
        assertEquals("23h 59m", new Elapsed(Duration.ofMinutes(LAST_MINUTE_OF_A_DAY)).written());
    }

    /*
     * A long watch was once reported as taking 3126m 4s, a sum the reader had to work out to learn it
     * was two days.
     */
    @Test
    void writesAWaitOfADayOrMoreInDaysAndHours() {
        assertEquals("1d 0h", new Elapsed(Duration.ofDays(ONE_DAY)).written());
        assertEquals(
            "2d 4h",
            new Elapsed(Duration.ofMinutes(REPORTED_WATCH_MINUTES).plusSeconds(REPORTED_WATCH_SECONDS)).written()
        );
        assertEquals("40d 6h", new Elapsed(Duration.ofHours(FORTY_DAYS_SIX)).written());
    }

    /*
     * The wall clock can be set back while a run goes on, which measures the run as negative.
     */
    @Test
    void writesANegativeWaitAsNone() {
        assertEquals("0.0s", new Elapsed(Duration.ofMillis(-HALF_A_SECOND)).written());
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
