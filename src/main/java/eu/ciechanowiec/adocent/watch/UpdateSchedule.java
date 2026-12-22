package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.FileDigests;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * When the next update is due.
 *
 * <p>An update is due once the watched files stand in a state no update has converted yet and have
 * stood in it for the quiet period, so a burst of saves starts one update rather than one for each
 * save. The first reading is due at once, because nothing has been converted at all.
 *
 * <p>The schedule is a value: reading the files and starting an update each give the schedule that
 * follows, which leaves deciding when an update is due free of any clock but the one handed in.
 *
 * @param seen      the latest state the files were read in
 * @param since     when the files came to that state
 * @param converted the state the latest update converted, if any update started yet
 */
record UpdateSchedule(FileDigests seen, Instant since, Optional<FileDigests> converted) {

    /**
     * How long the files have to stand in one state before an update converts it.
     */
    static final Duration QUIET = Duration.ofMillis(300);

    /**
     * Starts a schedule from the first reading, which is due at once.
     *
     * @param first the state the files were first read in
     * @return the schedule
     */
    static UpdateSchedule from(FileDigests first) {
        return new UpdateSchedule(first, Instant.EPOCH, Optional.empty());
    }

    /**
     * Takes a new reading of the files into account.
     *
     * @param now the state the files were read in
     * @param at  when they were read
     * @return the schedule following the reading
     */
    UpdateSchedule observed(FileDigests now, Instant at) {
        return now.equals(this.seen()) ? this : new UpdateSchedule(now, at, this.converted());
    }

    /**
     * Tells whether an update is due.
     *
     * @param now the current time
     * @return whether the latest state is unconverted and has been quiet for the quiet period
     */
    boolean due(Instant now) {
        return this.converted().filter(this.seen()::equals).isEmpty() && !now.isBefore(this.since().plus(QUIET));
    }

    /**
     * Records that an update of the latest state started.
     *
     * @return the schedule following the start
     */
    UpdateSchedule started() {
        return new UpdateSchedule(this.seen(), this.since(), Optional.of(this.seen()));
    }

    /**
     * Records what the update that started last read, which may be more files than it started with.
     *
     * @param read the state of every file the update is known to have read
     * @return the schedule following the update
     */
    UpdateSchedule finished(FileDigests read) {
        return new UpdateSchedule(read, this.since(), Optional.of(read));
    }
}
