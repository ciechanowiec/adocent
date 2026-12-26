package eu.ciechanowiec.adocent.preview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileDigestsTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String MISSING = "chapter.adoc";

    private static final String TITLE = "= Title\n";

    @Test
    @SneakyThrows
    void readsTheSameBytesAsTheSameState(@TempDir Path first, @TempDir Path second) {
        Files.writeString(first.resolve(DOCUMENT), TITLE);
        Files.writeString(second.resolve(DOCUMENT), TITLE);
        assertEquals(
            new FileDigest(first.resolve(DOCUMENT)).value(), new FileDigest(second.resolve(DOCUMENT)).value()
        );
    }

    @Test
    @SneakyThrows
    void readsOtherBytesAsAnotherState(@TempDir Path root) {
        Path file = root.resolve(DOCUMENT);
        Files.writeString(file, TITLE);
        String before = new FileDigest(file).value();
        Files.writeString(file, "= Other Title\n");
        assertNotEquals(before, new FileDigest(file).value());
    }

    @Test
    @SneakyThrows
    void readsAMissingFileAndADirectoryAsAbsent(@TempDir Path root) {
        Files.createDirectory(root.resolve("images"));
        assertEquals(
            List.of(FileDigest.ABSENT, FileDigest.ABSENT),
            List.of(new FileDigest(root.resolve(MISSING)).value(), new FileDigest(root.resolve("images")).value())
        );
    }

    @Test
    @SneakyThrows
    void namesEveryFileOnceByItsPathRelativeToTheRoot(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), TITLE);
        FileDigests states = FileDigests.read(root, List.of(DOCUMENT, MISSING, DOCUMENT));
        assertEquals(List.of(DOCUMENT, MISSING), List.copyOf(states.states().keySet()));
        assertEquals(FileDigest.ABSENT, states.states().get(MISSING));
    }

    @Test
    @SneakyThrows
    void tellsWhetherAnotherRootHoldsTheFilesInTheSameStates(@TempDir Path host, @TempDir Path mounted) {
        Files.writeString(host.resolve(DOCUMENT), TITLE);
        Files.writeString(mounted.resolve(DOCUMENT), TITLE);
        FileDigests read = FileDigests.read(host, List.of(DOCUMENT));
        assertTrue(read.seenUnder(mounted));
        Files.writeString(mounted.resolve(DOCUMENT), "= Older Title\n");
        assertFalse(read.seenUnder(mounted));
    }

    @Test
    @SneakyThrows
    void readsAFileItMayNotOpenAsUnreadable(@TempDir Path root) {
        Path file = root.resolve(DOCUMENT);
        Files.writeString(file, TITLE);
        Files.setPosixFilePermissions(file, Set.of());
        assertEquals(FileDigest.UNREADABLE, new FileDigest(file).value());
    }

    @Test
    void keepsNoHoldOnTheMapItWasMadeFrom() {
        Map<String, String> read = new HashMap<>(Map.of(DOCUMENT, FileDigest.ABSENT));
        FileDigests states = FileDigests.of(read);
        read.put(MISSING, FileDigest.ABSENT);
        assertEquals(Map.of(DOCUMENT, FileDigest.ABSENT), states.states());
    }
}
