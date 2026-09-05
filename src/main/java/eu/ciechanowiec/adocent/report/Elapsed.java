package eu.ciechanowiec.adocent.report;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/**
 * How long a run took, written the way a person reads a wait.
 *
 * <p>A wait shorter than a minute is written to a tenth of a second, because that is the resolution at
 * which one run is told from another. A longer one is written in whole minutes and seconds, because a
 * tenth of a second says nothing about a wait a person already stopped watching.
 *
 * <p>The number is written against the root locale rather than the locale of the machine, so a run on
 * a machine whose language separates a fraction with a comma writes the wait the way the rest of the
 * output is written.
 *
 * @param measured how long the run took
 */
public record Elapsed(Duration measured) {

    private static final int SECONDS_PER_MINUTE = 60;

    private static final double MILLIS_PER_SECOND = 1000.0;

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
        long seconds = this.measured().toSeconds();
        if (seconds < SECONDS_PER_MINUTE) {
            return String.format(
                Locale.ROOT, "%.1fs", this.measured().toMillis() / MILLIS_PER_SECOND
            );
        }
        return String.format(
            Locale.ROOT, "%dm %ds", seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE
        );
    }
}
