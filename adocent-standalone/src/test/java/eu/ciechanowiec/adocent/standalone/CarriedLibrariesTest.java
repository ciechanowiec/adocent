package eu.ciechanowiec.adocent.standalone;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CarriedLibrariesTest {

    private static final String GRAMMAR = "adocent-lib/grammar.jar";

    private static final String DICTIONARY = "adocent-lib/dictionary.jar";

    private static final String ARCHIVE = "adocent.jar";

    @Test
    void namesTheCarriedLibrariesInTheOrderTheManifestNamesThem(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR + " " + DICTIONARY);
        assertEquals(List.of(GRAMMAR, DICTIONARY), new CarriedLibraries(archive).named());
    }

    @Test
    void namesNoClassPathEntryOutsideTheCarriedDirectory(@TempDir Path workspace) {
        Path archive = archiveCarrying(
            workspace, "other.jar adocent-lib/../escape.jar adocent-lib/ adocent-library.jar " + GRAMMAR
        );
        assertEquals(List.of(GRAMMAR), new CarriedLibraries(archive).named());
    }

    @Test
    void namesNothingWhereTheManifestNamesNoClassPath(@TempDir Path workspace) {
        Path archive = CarriedArchive.withClassPath(workspace.resolve(ARCHIVE), Optional.empty(), Map.of());
        assertEquals(List.of(), new CarriedLibraries(archive).named());
    }

    @Test
    void namesNothingWhereTheArchiveHasNoManifest(@TempDir Path workspace) {
        Path archive = CarriedArchive.withResources(workspace.resolve(ARCHIVE), Map.of("note.txt", "note"));
        assertEquals(List.of(), new CarriedLibraries(archive).named());
    }

    @SneakyThrows
    @Test
    void failsToNameTheLibrariesOfAFileThatIsNoArchive(@TempDir Path workspace) {
        Path archive = Files.writeString(workspace.resolve(ARCHIVE), "not an archive");
        CarriedLibraries libraries = new CarriedLibraries(archive);
        assertThrows(UncheckedIOException.class, libraries::named);
    }

    @Test
    void readsNoLibraryAsUnpackedWhereNothingIsBesideTheArchive(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR + " " + DICTIONARY);
        assertFalse(new CarriedLibraries(archive).unpackedBeside());
    }

    @Test
    void readsTheLibrariesAsNotUnpackedWhereOnlySomeAreBesideTheArchive(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR + " " + DICTIONARY);
        besideArchive(workspace, GRAMMAR);
        assertFalse(new CarriedLibraries(archive).unpackedBeside());
    }

    @Test
    void readsTheLibrariesAsUnpackedWhereEveryOneIsBesideTheArchive(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR + " " + DICTIONARY);
        besideArchive(workspace, GRAMMAR);
        besideArchive(workspace, DICTIONARY);
        assertTrue(new CarriedLibraries(archive).unpackedBeside());
    }

    @SneakyThrows
    @Test
    void doesNotReadADirectoryAsAnUnpackedLibrary(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR);
        Files.createDirectories(workspace.resolve(GRAMMAR));
        assertFalse(new CarriedLibraries(archive).unpackedBeside());
    }

    @SneakyThrows
    @Test
    void unpacksEachLibraryByteForByteAtItsPathInTheDirectory(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR + " " + DICTIONARY);
        Path directory = Files.createDirectory(workspace.resolve("unpacked"));
        List<Path> unpacked = new CarriedLibraries(archive).unpackedInto(directory);
        assertAll(
            () -> assertEquals(List.of(directory.resolve(GRAMMAR), directory.resolve(DICTIONARY)), unpacked),
            () -> assertArrayEquals(libraryOf("grammar"), Files.readAllBytes(directory.resolve(GRAMMAR))),
            () -> assertArrayEquals(libraryOf("dictionary"), Files.readAllBytes(directory.resolve(DICTIONARY)))
        );
    }

    @SneakyThrows
    @Test
    void refusesToUnpackALibraryTheArchiveNamesButDoesNotCarry(@TempDir Path workspace) {
        Path archive = CarriedArchive.withClassPath(
            workspace.resolve(ARCHIVE), Optional.of(GRAMMAR), Map.of("note.txt", new byte[] {1})
        );
        Path directory = Files.createDirectory(workspace.resolve("unpacked"));
        CarriedLibraries libraries = new CarriedLibraries(archive);
        IOException refused = assertThrows(IOException.class, () -> libraries.unpackedInto(directory));
        assertTrue(String.valueOf(refused.getMessage()).contains(GRAMMAR));
    }

    @SneakyThrows
    @Test
    void readsTheArchiveAndTheUnpackedLibrariesThroughALoaderOfItsOwn(@TempDir Path workspace) {
        Path archive = archiveCarrying(workspace, GRAMMAR);
        Path directory = Files.createDirectory(workspace.resolve("unpacked"));
        CarriedLibraries libraries = new CarriedLibraries(archive);
        try (URLClassLoader loader = libraries.loader(libraries.unpackedInto(directory))) {
            assertAll(
                () -> assertNotNull(loader.getResource("own.txt")),
                () -> assertEquals("grammar", textOf(loader)),
                () -> assertNull(loader.getResource(CarriedLibrariesTest.class.getName().replace('.', '/') + ".class")),
                () -> assertSame(ClassLoader.getPlatformClassLoader(), loader.getParent())
            );
        }
    }

    @SneakyThrows
    private static void besideArchive(Path workspace, String library) {
        Files.createDirectories(workspace.resolve(library).getParent());
        Files.writeString(workspace.resolve(library), library);
    }

    private static Path archiveCarrying(Path workspace, String classPath) {
        return CarriedArchive.withClassPath(
            workspace.resolve(ARCHIVE), Optional.of(classPath),
            Map.of(
                "own.txt", "own".getBytes(StandardCharsets.UTF_8), GRAMMAR, libraryOf("grammar"), DICTIONARY,
                libraryOf("dictionary")
            )
        );
    }

    @SneakyThrows
    private static byte[] libraryOf(String name) {
        Path library = Files.createTempFile("carried-", ".jar");
        try {
            CarriedArchive.withResources(library, Map.of(name + ".txt", name));
            return Files.readAllBytes(library);
        } finally {
            Files.delete(library);
        }
    }

    @SneakyThrows
    private static String textOf(ClassLoader loader) {
        try (InputStream content = Objects.requireNonNull(loader.getResourceAsStream("grammar.txt"))) {
            return new String(content.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
