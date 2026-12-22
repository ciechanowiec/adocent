package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognizedText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the cache writes down and reads back: a recognized text, a recognized nothing, and neither a
 * text read straight out of a source nor a source whose bytes could not be digested. The directory
 * ignores itself in Git, the entry is named by the digest of the source, and a cache that cannot be
 * written is passed over.
 */
class RecognitionCacheTest {

    private static final String SOURCE = "source.png";

    private static final String BYTES = "the bytes of a picture";

    private static final String READ = "The text the models read.";

    private static final Path CACHE = Path.of(".adocent", "cache");

    private static final Path RECOGNITION = CACHE.resolve("recognition");

    private static final String IGNORED = "*\n";

    @Test
    void readsBackWhatItWroteDown(@TempDir Path root) {
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        ArchiveState state = written(root);
        cache.remember(state, ReadText.recognized(Optional.of(RecognizedText.kept(READ))));
        Optional<ReadText> remembered = cache.remembered(state);
        assertEquals(Optional.of(READ), remembered.orElseThrow().text());
        assertTrue(remembered.orElseThrow().recognized());
    }

    @Test
    void readsBackANothingTheModelsRecognized(@TempDir Path root) {
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        ArchiveState state = written(root);
        cache.remember(state, ReadText.recognized(Optional.empty()));
        Optional<ReadText> remembered = cache.remembered(state);
        assertTrue(remembered.isPresent());
        assertTrue(remembered.orElseThrow().text().isEmpty());
    }

    @Test
    void writesDownNothingReadStraightOutOfASource(@TempDir Path root) {
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        ArchiveState state = written(root);
        cache.remember(state, ReadText.read(Optional.of(READ)));
        assertTrue(cache.remembered(state).isEmpty());
        assertFalse(Files.exists(root.resolve(CACHE)));
    }

    @Test
    void writesDownNothingForBytesItCouldNotDigest(@TempDir Path root) {
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        ArchiveState state = ArchiveState.of(root.resolve(SOURCE));
        cache.remember(state, ReadText.recognized(Optional.of(RecognizedText.kept(READ))));
        assertTrue(cache.remembered(state).isEmpty());
        assertFalse(Files.exists(root.resolve(CACHE)));
    }

    @Test
    @SneakyThrows
    void ignoresItselfInGitAndNamesTheEntryByTheDigest(@TempDir Path root) {
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        ArchiveState state = written(root);
        cache.remember(state, ReadText.recognized(Optional.of(RecognizedText.kept(READ))));
        cache.remember(state, ReadText.recognized(Optional.of(RecognizedText.kept(READ))));
        assertEquals(IGNORED, Files.readString(root.resolve(CACHE).resolve(".gitignore")));
        try (Stream<Path> entries = Files.walk(root.resolve(RECOGNITION))) {
            assertEquals(
                List.of(state.digest()),
                entries.filter(Files::isRegularFile).map(entry -> entry.getFileName().toString()).toList()
            );
        }
    }

    @Test
    @SneakyThrows
    void passesOverACacheItCannotWrite(@TempDir Path root) {
        Files.createDirectories(root.resolve(CACHE).getParent());
        Files.writeString(root.resolve(CACHE), BYTES);
        RecognitionCache cache = new RecognitionCache(new ProjectRepository(root));
        ArchiveState state = written(root);
        cache.remember(state, ReadText.recognized(Optional.of(RecognizedText.kept(READ))));
        assertTrue(cache.remembered(state).isEmpty());
    }

    @SneakyThrows
    private static ArchiveState written(Path root) {
        Path source = root.resolve(SOURCE);
        Files.writeString(source, BYTES);
        return ArchiveState.of(source);
    }
}
