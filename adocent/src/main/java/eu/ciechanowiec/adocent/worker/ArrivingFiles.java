package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.preview.FileDigests;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.Stream;

/**
 * The wait for the files of the project repository to reach the states the host read them in.
 *
 * <p>The author may save a file again between the moment the host reads it and the moment the
 * worker does. Rendering that later state would answer for a state the host hasn't read yet, so the
 * files are read again until they match or the patience runs out, and a later update renders the
 * later state.
 *
 * @param root     the project repository root as this side sees it
 * @param patience how long to wait before giving up
 */
record ArrivingFiles(Path root, Duration patience) {

    private static final Duration STEP = Duration.ofMillis(50);

    /**
     * Waits for the files to reach the given states.
     *
     * @param expected the states the host read the files in
     * @return whether the files reached those states before the patience ran out
     */
    boolean arrived(FileDigests expected) {
        Instant deadline = Instant.now().plus(this.patience());
        return expected.seenUnder(this.root())
            || Stream.generate(() -> this.readAfterPause(expected))
                .takeWhile(_ -> Instant.now().isBefore(deadline))
                .anyMatch(Boolean::booleanValue);
    }

    /*
     * An interrupted pause ends the wait early rather than late, because whoever interrupted the
     * thread wants it back. The files are still read once more, so the answer stays the truth.
     */
    private boolean readAfterPause(FileDigests expected) {
        try {
            Thread.sleep(STEP);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
        return expected.seenUnder(this.root());
    }
}
