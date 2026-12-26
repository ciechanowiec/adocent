package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.eclipse.aether.artifact.Artifact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LibraryLockTest {

    private static final String ENTRY = "META-INF/adocent/libraries.lock";

    private static final String DIGEST = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private static final String COORDINATES = "com.github.jnr:jffi:jar:native:1.3.13";

    @Test
    void readsTheLibrariesInTheOrderOfTheClassPath(@TempDir Path workspace) {
        Path archive = archive(workspace, ENTRY, "%s a:b:jar:1%n%s %s%n".formatted(DIGEST, DIGEST, COORDINATES));
        assertEquals(
            List.of(new LockedLibrary(DIGEST, "a:b:jar:1"), new LockedLibrary(DIGEST, COORDINATES)),
            LibraryLock.of(archive).libraries()
        );
    }

    @Test
    void namesTheClassifierOfALibraryThatHasOne() {
        Artifact artifact = LockedLibrary.of(DIGEST + " " + COORDINATES).artifact();
        assertEquals("native", artifact.getClassifier());
        assertEquals("1.3.13", artifact.getVersion());
    }

    @Test
    void refusesAnArchiveWithoutALock(@TempDir Path workspace) {
        Path archive = archive(workspace, "other.txt", "other");
        IllegalStateException refused = assertThrows(IllegalStateException.class, () -> LibraryLock.of(archive));
        assertTrue(String.valueOf(refused.getMessage()).endsWith("carries no " + ENTRY));
    }

    @SneakyThrows
    @Test
    void refusesAFileThatIsNoArchive(@TempDir Path workspace) {
        Path file = Files.writeString(workspace.resolve("adocent.jar"), "not an archive");
        assertThrows(UncheckedIOException.class, () -> LibraryLock.of(file));
    }

    @Test
    void refusesALineWithoutCoordinates() {
        assertThrows(IllegalStateException.class, () -> LockedLibrary.of(DIGEST));
    }

    @SneakyThrows
    @Test
    void acceptsOnlyTheFileTheDigestWasTakenOf(@TempDir Path workspace) {
        LockedLibrary library = new LockedLibrary(DIGEST, COORDINATES);
        Path released = Files.writeString(workspace.resolve("released.jar"), "abc");
        Path altered = Files.writeString(workspace.resolve("altered.jar"), "abd");
        assertDoesNotThrow(() -> library.verified(released));
        IllegalStateException refused = assertThrows(
            IllegalStateException.class, () -> library.verified(altered)
        );
        assertTrue(String.valueOf(refused.getMessage()).contains(COORDINATES));
        assertThrows(UncheckedIOException.class, () -> library.verified(workspace.resolve("absent.jar")));
    }

    @SneakyThrows
    private static Path archive(Path workspace, String entry, String content) {
        Path archive = workspace.resolve("adocent.jar");
        try (OutputStream file = Files.newOutputStream(archive); ZipOutputStream zip = new ZipOutputStream(file)) {
            zip.putNextEntry(new ZipEntry(entry));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return archive;
    }
}
