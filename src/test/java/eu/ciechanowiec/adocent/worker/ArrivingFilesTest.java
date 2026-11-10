package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.preview.FileDigests;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArrivingFilesTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String SAVED = "= Saved Title\n";

    private static final String EARLIER = "= Earlier Title\n";

    private static final FileDigests NEVER_WRITTEN = FileDigests.of(Map.of(DOCUMENT, "0123"));

    private static final Duration LONG_PATIENCE = Duration.ofSeconds(10);

    private static final Duration SHORT_PATIENCE = Duration.ofMillis(200);

    /*
     * The change is written only once the waiting thread is seen pausing between two readings, which
     * is what proves the first reading missed it and a later one found it.
     */
    @Test
    @SneakyThrows
    void waitsForAChangeThatArrivesLate(@TempDir Path host, @TempDir Path mounted) {
        Files.writeString(host.resolve(DOCUMENT), SAVED);
        Files.writeString(mounted.resolve(DOCUMENT), EARLIER);
        FileDigests saved = FileDigests.read(host, List.of(DOCUMENT));
        Thread waiting = Thread.currentThread();
        Thread late = Thread.ofVirtual().start(() -> arrivedOncePaused(waiting, mounted));
        boolean seen = new ArrivingFiles(mounted, LONG_PATIENCE).arrived(saved);
        late.join(LONG_PATIENCE);
        assertTrue(seen);
    }

    @Test
    @SneakyThrows
    void givesUpOnceThePatienceRunsOut(@TempDir Path mounted) {
        Files.writeString(mounted.resolve(DOCUMENT), EARLIER);
        assertFalse(new ArrivingFiles(mounted, SHORT_PATIENCE).arrived(NEVER_WRITTEN));
    }

    @Test
    @SneakyThrows
    void readsOnceMoreWhenItsWaitIsInterrupted(@TempDir Path mounted) {
        Files.writeString(mounted.resolve(DOCUMENT), EARLIER);
        Thread.currentThread().interrupt();
        boolean seen = new ArrivingFiles(mounted, SHORT_PATIENCE).arrived(NEVER_WRITTEN);
        assertTrue(Thread.interrupted());
        assertFalse(seen);
    }

    @SneakyThrows
    private static void arrivedOncePaused(Thread waiting, Path mounted) {
        Instant deadline = Instant.now().plus(LONG_PATIENCE);
        while (waiting.getState() != Thread.State.TIMED_WAITING && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        Files.writeString(mounted.resolve(DOCUMENT), SAVED);
    }
}
