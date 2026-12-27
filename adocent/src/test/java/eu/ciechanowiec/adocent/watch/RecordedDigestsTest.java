package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.preview.FileDigest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The reading handed in is the real digest of the bytes, counted on its way through, so a test can
 * tell a state read from the bytes from a state taken from the record.
 */
class RecordedDigestsTest {

    private static final String PICTURE = "picture.png";

    private static final String CHANGED = "unix:ctime";

    private static final Duration AT_ONCE = Duration.ZERO;

    private static final Duration AN_HOUR = Duration.ofHours(1);

    private static final int ONCE = 1;

    private static final int TWICE = 2;

    @Test
    @SneakyThrows
    void readsAFileThatStandsAsItWasReadOnlyOnce(@TempDir Path root) {
        Path file = Files.writeString(root.resolve(PICTURE), "before\n");
        AtomicInteger reads = new AtomicInteger();
        RecordedDigests digests = new RecordedDigests(AT_ONCE, counted(reads));
        String first = digests.of(file);
        assertEquals(first, digests.of(file));
        assertEquals(new FileDigest(file).value(), first);
        assertEquals(ONCE, reads.get());
    }

    /*
     * The digests here allow no time for a change to settle, so the file is written until the clock of the
     * file system has moved on. On Linux, two writes close together can share a tick of it.
     */
    @Test
    @SneakyThrows
    void readsAgainAFileWrittenWithItsSizeAndModificationTimePutBack(@TempDir Path root) {
        Path file = Files.writeString(root.resolve(PICTURE), "before\n");
        FileTime modified = Files.getLastModifiedTime(file);
        AtomicInteger reads = new AtomicInteger();
        RecordedDigests digests = new RecordedDigests(AT_ONCE, counted(reads));
        String before = digests.of(file);
        Object changed = Files.getAttribute(file, CHANGED);
        while (changed.equals(Files.getAttribute(file, CHANGED))) {
            Files.writeString(file, "after!\n");
            Files.setLastModifiedTime(file, modified);
        }
        assertNotEquals(before, digests.of(file));
        assertEquals(TWICE, reads.get());
    }

    @Test
    @SneakyThrows
    void readsAgainAFileChangedTooRecentlyToTrustItsStamp(@TempDir Path root) {
        Path file = Files.writeString(root.resolve(PICTURE), "before\n");
        AtomicInteger reads = new AtomicInteger();
        RecordedDigests digests = new RecordedDigests(AN_HOUR, counted(reads));
        digests.of(file);
        digests.of(file);
        assertEquals(TWICE, reads.get());
    }

    @Test
    @SneakyThrows
    void readsAMissingFileAsAbsentEveryTime(@TempDir Path root) {
        Path file = root.resolve(PICTURE);
        AtomicInteger reads = new AtomicInteger();
        RecordedDigests digests = new RecordedDigests(AT_ONCE, counted(reads));
        assertEquals(FileDigest.ABSENT, digests.of(file));
        Files.writeString(file, "created\n");
        assertEquals(new FileDigest(file).value(), digests.of(file));
        assertEquals(TWICE, reads.get());
    }

    @Test
    @SneakyThrows
    void readsAgainAFileNoLongerWatchedOnceItIsWatchedAgain(@TempDir Path root) {
        Path file = Files.writeString(root.resolve(PICTURE), "before\n");
        AtomicInteger reads = new AtomicInteger();
        RecordedDigests digests = new RecordedDigests(AT_ONCE, counted(reads));
        digests.of(file);
        digests.retained(List.of());
        digests.of(file);
        assertEquals(TWICE, reads.get());
    }

    private static Function<Path, String> counted(AtomicInteger reads) {
        return file -> {
            reads.incrementAndGet();
            return new FileDigest(file).value();
        };
    }

    @Test
    @SneakyThrows
    void tellsAFileChangedLongBeforeAMomentFromOneChangedAroundIt(@TempDir Path root) {
        Path file = Files.writeString(root.resolve(PICTURE), "before\n");
        RecordedDigests digests = new RecordedDigests();
        Instant now = Instant.now();
        assertTrue(digests.unchangedSince(file, now.plus(AN_HOUR)));
        assertFalse(digests.unchangedSince(file, now));
        assertFalse(digests.unchangedSince(file, now.minus(AN_HOUR)));
    }

    @Test
    void knowsNoLastChangeOfAMissingFile(@TempDir Path root) {
        assertFalse(new RecordedDigests().unchangedSince(root.resolve(PICTURE), Instant.now().plus(AN_HOUR)));
    }
}
