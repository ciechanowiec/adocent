package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CarriedDirectoryTest {

    private static final String CARRIED = "/embedded/vocabulary/neutral";

    private static final String ABSENT = "/embedded/vocabulary/no-such-directory";

    private static final String INSIDE = "embedded/vocabulary/neutral";

    private static final String SUFFIX = ".txt";

    @Test
    void readsEveryCarriedFileOfTheDirectory() {
        List<CarriedResource> carried = new CarriedDirectory(CARRIED).files(SUFFIX);
        assertFalse(carried.isEmpty());
        assertTrue(carried.stream().noneMatch(resource -> resource.text().isEmpty()));
    }

    @Test
    void ordersTheFilesByName() {
        List<String> read = new CarriedDirectory(CARRIED).files(SUFFIX).stream()
            .map(CarriedResource::path)
            .toList();
        assertEquals(read.stream().sorted().toList(), read);
    }

    @Test
    void keepsOnlyTheFilesWhoseNameEndsInTheSuffix() {
        assertEquals(List.of(), new CarriedDirectory(CARRIED).files(".no-such-suffix"));
    }

    @Test
    void namesTheMissingDirectoryInTheDiagnostic() {
        CarriedDirectory absent = new CarriedDirectory(ABSENT);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> absent.files(SUFFIX)
        );
        assertEquals(
            "The adocent JAR carries no directory %s".formatted(ABSENT), failure.getMessage()
        );
    }

    /*
     * Whether this build loads its resources from an archive or from a directory of compiled
     * classes is the build's decision, so the archive reading is reached by naming an archive
     * rather than by hoping the run was packaged as one.
     */
    @Test
    void readsADirectoryOfAnArchiveTheSameWay(@TempDir Path workspace) {
        URI located = URI.create("jar:%s!/%s".formatted(archive(workspace).toUri(), INSIDE));
        assertEquals(List.of("first.txt", "second.txt"), CarriedDirectory.names(located, SUFFIX));
    }

    /*
     * An archive that opens as an archive and then reads as a damaged one fails while it is being
     * opened, which is the one place the reading of a carried directory can fail for a reason other
     * than the directory being absent.
     */
    @Test
    void namesTheArchiveItCouldNotRead(@TempDir Path workspace) {
        URI located = URI.create("jar:%s!/%s".formatted(damaged(workspace).toUri(), INSIDE));
        UncheckedIOException failure = assertThrows(
            UncheckedIOException.class, () -> CarriedDirectory.names(located, SUFFIX)
        );
        assertEquals("Reading %s failed".formatted(located), failure.getMessage());
    }

    /*
     * A file is not a directory, so listing one fails where listing a directory would have read it.
     */
    @Test
    void namesTheDirectoryItCouldNotList(@TempDir Path workspace) {
        Path plain = written(workspace);
        UncheckedIOException failure = assertThrows(
            UncheckedIOException.class, () -> CarriedDirectory.names(plain.toUri(), SUFFIX)
        );
        assertEquals("Listing %s failed".formatted(plain), failure.getMessage());
    }

    /*
     * The first four bytes are the ones that make a file an archive, and nothing follows them that
     * an archive needs, so the reading gets far enough to fail rather than being turned away.
     */
    @SneakyThrows
    private static Path damaged(Path workspace) {
        return Files.write(
            workspace.resolve("damaged.jar"), new byte[] {'P', 'K', 3, 4, 0, 0, 0, 0}
        );
    }

    @SneakyThrows
    private static Path written(Path workspace) {
        return Files.writeString(workspace.resolve("not-an-archive.txt"), "adocent\n");
    }

    @SneakyThrows
    private static Path archive(Path workspace) {
        Path built = workspace.resolve("carried.jar");
        try (
            OutputStream opened = Files.newOutputStream(built);
            ZipOutputStream archived = new ZipOutputStream(opened)
        ) {
            entry(archived, "second.txt");
            entry(archived, "first.txt");
            entry(archived, "third.md");
        }
        return built;
    }

    @SneakyThrows
    private static void entry(ZipOutputStream archived, String name) {
        archived.putNextEntry(new ZipEntry("%s/%s".formatted(INSIDE, name)));
        archived.write("adocent\n".getBytes(StandardCharsets.UTF_8));
        archived.closeEntry();
    }
}
