package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.FileDigest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The digests of the watched files, each read again only once its file may hold other bytes.
 *
 * <p>A digest is recorded together with what the system says of the file it was read from: its
 * device, its identity, its size, its modification time and its status change time. The status change
 * time is set by the system on every write, rename and change of permissions, and no program can set
 * it back, so a file that still answers the same five values holds the bytes it held when it was read.
 * The modification time alone would not do, because a program can write a file and then put its
 * modification time back.
 *
 * <p>A clock that ticks coarser than writes come leaves a write in the same tick as the one before
 * it with the same status change time, so a file is read again for as long as its last change is
 * recent enough to share a tick with a write still to come. A system that doesn't report the status
 * change time has every file read again on every reading, which is what every reading did before
 * anything was recorded.
 */
final class RecordedDigests {

    /**
     * How long after its last change a file is still read again, whatever it answers.
     */
    static final Duration SETTLING = Duration.ofSeconds(3);

    private static final String ATTRIBUTES = "unix:dev,ino,size,lastModifiedTime,ctime";

    private static final String CHANGED = "ctime";

    private final Duration settling;

    private final Function<Path, String> digest;

    private final Map<Path, Recorded> recorded;

    /**
     * Records the digests of the bytes of the files.
     */
    RecordedDigests() {
        this(SETTLING, file -> new FileDigest(file).value());
    }

    /**
     * Records the digests the given reading gives.
     *
     * @param settling how long after its last change a file is still read again
     * @param digest   the reading of the state of one file
     */
    RecordedDigests(Duration settling, Function<Path, String> digest) {
        this.settling = settling;
        this.digest = digest;
        this.recorded = new ConcurrentHashMap<>();
    }

    /**
     * Gives the state of one file, read again only when the file may have changed since it was read.
     *
     * @param file the file
     * @return the state of the file, as {@link FileDigest} reads it
     */
    String of(Path file) {
        Instant now = Instant.now();
        Optional<Map<String, Object>> stamp = stamp(file);
        return stamp.flatMap(current -> this.recordedAt(file, current))
            .map(Recorded::state)
            .orElseGet(() -> this.read(file, stamp, now));
    }

    private Optional<Recorded> recordedAt(Path file, Map<String, Object> stamp) {
        return Optional.ofNullable(this.recorded.get(file)).filter(earlier -> earlier.stamp().equals(stamp));
    }

    /**
     * Tells whether a file has held its present bytes since before a moment.
     *
     * <p>The file has to have changed longer before the moment than two changes can share a tick of
     * the clock, so a write that came after the moment is never taken for one that came before it. A
     * file that isn't there, and a file on a system that reports no status change time, has no such
     * change to go by.
     *
     * @param file   the file
     * @param moment the moment
     * @return whether everything read from the file since the moment was what it holds now
     */
    boolean unchangedSince(Path file, Instant moment) {
        return stamp(file).filter(taken -> this.settled(taken, moment)).isPresent();
    }

    /**
     * Forgets every file but the given ones, so a file no longer watched leaves nothing behind.
     *
     * @param files the files still watched
     */
    void retained(Collection<Path> files) {
        this.recorded.keySet().retainAll(files);
    }

    /*
     * The stamp is taken before the bytes are read, so a write landing while they are read changes the
     * status change time after the stamp was taken, and the next reading reads the file again.
     */
    private String read(Path file, Optional<Map<String, Object>> stamp, Instant now) {
        String state = this.digest.apply(file);
        stamp.filter(taken -> this.settled(taken, now)).ifPresentOrElse(
            taken -> this.recorded.put(file, new Recorded(taken, state)), () -> this.recorded.remove(file)
        );
        return state;
    }

    /*
     * A stamp is taken only where the system answers every attribute it asks for, the status change
     * time among them.
     */
    private boolean settled(Map<String, Object> stamp, Instant now) {
        Instant changed = Optional.ofNullable(stamp.get(CHANGED)).map(FileTime.class::cast).map(FileTime::toInstant)
            .orElseThrow(() -> new IllegalStateException("The system gave a file no status change time"));
        return changed.plus(this.settling).isBefore(now);
    }

    /*
     * A file that isn't there has no stamp, and neither has a file on a system that keeps no status
     * change time, so neither is ever recorded.
     */
    private static Optional<Map<String, Object>> stamp(Path file) {
        try {
            return Optional.of(Map.copyOf(Files.readAttributes(file, ATTRIBUTES, LinkOption.NOFOLLOW_LINKS)));
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException _) {
            return Optional.empty();
        }
    }

    /*
     * The state a file was read in, and what the system said of the file just before it was read.
     */
    private record Recorded(Map<String, Object> stamp, String state) {

        Recorded {
            stamp = Map.copyOf(stamp);
        }
    }
}
