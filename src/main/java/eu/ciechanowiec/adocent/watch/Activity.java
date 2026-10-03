package eu.ciechanowiec.adocent.watch;

import java.util.Optional;

/**
 * Whether one kind of work of a preview is running, and what stopped it the last time it failed.
 *
 * <p>An update and a lint each go through the same three conditions: running, ended, and failed with
 * a reason. A failure is kept until the work succeeds again, so an open preview keeps saying what is
 * wrong while the author is still fixing it.
 *
 * @param running whether the work is running
 * @param failure what stopped the work the last time, when it failed and hasn't succeeded since
 */
record Activity(boolean running, Optional<String> failure) {

    /**
     * Work that isn't running and hasn't failed.
     *
     * @return the activity
     */
    static Activity idle() {
        return new Activity(false, Optional.empty());
    }

    Activity started() {
        return new Activity(true, this.failure());
    }

    Activity ended() {
        return new Activity(false, this.failure());
    }

    Activity failed(String reason) {
        return new Activity(false, Optional.of(reason));
    }
}
