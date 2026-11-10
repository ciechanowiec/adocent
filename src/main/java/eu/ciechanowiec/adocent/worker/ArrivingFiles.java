package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.preview.FileDigests;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.Stream;

/**
 * The wait for the files of the project repository to reach the states the host read them in.
 *
 * <p>The container sees the repository through a mount, and a mount may show a file a moment after
 * the host changed it. Rendering before the change arrives would render a state the host has already
 * left, so the files are read again until they match or the patience runs out.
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
