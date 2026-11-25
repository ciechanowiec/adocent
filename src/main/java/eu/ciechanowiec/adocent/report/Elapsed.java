package eu.ciechanowiec.adocent.report;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.function.ToLongFunction;

/**
 * How long a run took, written the way a person reads a wait.
 *
 * <p>A wait shorter than a minute is written to a tenth of a second, because that is the resolution at
 * which one run is told from another. A longer one is written in its largest whole unit and the unit
 * below it: minutes and seconds, hours and minutes, or days and hours. A finer unit says nothing about a
 * wait a person already stopped watching, and a count of minutes in the thousands is a sum the reader
 * would have to work out.
 *
 * <p>Every unit is cut rather than rounded, so a wait never reads as a unit it has not yet reached. A
 * wait measured as negative, which a wall clock set back during the run can produce, is written as none.
 *
 * <p>The number is written against the root locale rather than the locale of the machine, so a run on
 * a machine whose language separates a fraction with a comma writes the wait the way the rest of the
 * output is written.
 *
 * @param measured how long the run took
 */
public record Elapsed(Duration measured) {

    private static final long MILLIS_PER_TENTH = 100;

    private static final long TENTHS_PER_SECOND = 10;

    private static final List<Scale> SCALES = List.of(
        new Scale(Duration::toDays, Duration::toHoursPart, "%dd %dh"),
        new Scale(Duration::toHours, Duration::toMinutesPart, "%dh %dm"),
        new Scale(Duration::toMinutes, Duration::toSecondsPart, "%dm %ds")
    );

    /**
     * Measures from a moment to now.
     *
     * @param started the moment the run began
     * @return how long the run has taken so far
     */
    public static Elapsed since(Instant started) {
        return new Elapsed(Duration.between(started, Instant.now()));
    }

    /**
     * Writes the wait.
     *
     * @return the wait as a person reads it
     */
    public String written() {
        Duration wait = this.measured().isNegative() ? Duration.ZERO : this.measured();
        return SCALES.stream()
            .filter(scale -> scale.reached(wait))
            .findFirst()
            .map(scale -> scale.written(wait))
            .orElseGet(() -> tenths(wait));
    }

    private static String tenths(Duration wait) {
        long tenths = wait.toMillis() / MILLIS_PER_TENTH;
        return String.format(Locale.ROOT, "%d.%ds", tenths / TENTHS_PER_SECOND, tenths % TENTHS_PER_SECOND);
    }

    /*
     * A unit a wait is written in once it reaches one whole of it, with the unit below it beside.
     */
    private record Scale(ToLongFunction<Duration> whole, ToLongFunction<Duration> rest, String pattern) {

        boolean reached(Duration wait) {
            return this.whole().applyAsLong(wait) > 0;
        }

        String written(Duration wait) {
            return String.format(
                Locale.ROOT, this.pattern(), this.whole().applyAsLong(wait), this.rest().applyAsLong(wait)
            );
        }
    }
}
