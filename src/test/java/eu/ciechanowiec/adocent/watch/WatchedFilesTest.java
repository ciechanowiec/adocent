package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import eu.ciechanowiec.adocent.preview.FileDigest;
import eu.ciechanowiec.adocent.preview.FileStates;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WatchedFilesTest {

    private static final String DOCUMENT = "README.adoc";

    private static final Duration LATER = Duration.ofMinutes(1);

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String VOCABULARY = ".adocent/vocabulary.txt";

    @Test
    @SneakyThrows
    void watchesTheDocumentAndTheFilesThatDecideHowItIsRendered(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), "= Title\n");
        FileStates states = new WatchedFiles(root, DOCUMENT).current();
        assertEquals(List.of(CONFIGURATION, VOCABULARY, DOCUMENT), List.copyOf(states.states().keySet()));
        assertEquals(FileDigest.ABSENT, states.states().get(CONFIGURATION));
    }

    @Test
    @SneakyThrows
    void readsAChangeOfTheBytesAsAnotherState(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, "= Title\n");
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT);
        FileStates before = watched.current();
        Files.writeString(document, "= Title\n\nA new paragraph.\n");
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsAWriteOfTheSameBytesAsTheSameState(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, "= Title\n");
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT);
        FileStates before = watched.current();
        Files.writeString(document, "= Title\n");
        Files.setLastModifiedTime(document, FileTime.from(Instant.now().plus(LATER)));
        assertEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void readsAReplacedFileAsAnotherState(@TempDir Path root) {
        Path document = root.resolve(DOCUMENT);
        Files.writeString(document, "= Title\n");
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT);
        FileStates before = watched.current();
        Path replacement = root.resolve("README.adoc.tmp");
        Files.writeString(replacement, "= Other\n");
        Files.move(replacement, document, StandardCopyOption.REPLACE_EXISTING);
        assertNotEquals(before, watched.current());
    }

    @Test
    @SneakyThrows
    void watchesEveryFileTheLatestRenderingRead(@TempDir Path root) {
        Files.writeString(root.resolve(DOCUMENT), "= Title\n");
        WatchedFiles watched = new WatchedFiles(root, DOCUMENT);
        watched.referencing(List.of(DOCUMENT, "parts/chapter.adoc"));
        FileStates before = watched.current();
        assertEquals(FileDigest.ABSENT, before.states().get("parts/chapter.adoc"));
        Files.createDirectories(root.resolve("parts"));
        Files.writeString(root.resolve("parts/chapter.adoc"), "A chapter.\n");
        FileStates after = watched.current();
        assertNotEquals(before, after);
        assertNotEquals(FileDigest.ABSENT, after.states().get("parts/chapter.adoc"));
    }

    @Test
    @SneakyThrows
    void readsADirectoryStandingWhereAFileWasAsAbsent(@TempDir Path root) {
        Files.createDirectory(root.resolve(DOCUMENT));
        assertEquals(FileDigest.ABSENT, new WatchedFiles(root, DOCUMENT).current().states().get(DOCUMENT));
    }
}
