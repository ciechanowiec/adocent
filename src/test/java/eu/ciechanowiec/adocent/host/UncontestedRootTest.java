package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UncontestedRootTest {

    private static final String DIRECTORY_PATH = ".vale";

    private static final String FILE_PATH = "vale.ini";

    @Test
    @SneakyThrows
    void passesInARepositoryHoldingNeitherRefusedPath(@TempDir Path workspace) {
        repository(workspace);
        assertDoesNotThrow(() -> new UncontestedRoot(workspace).verified());
    }

    /*
     * A directory belonging to no repository has no root to answer for, and the command that goes on
     * to require a repository is the one that states there is none.
     */
    @Test
    void passesOutsideAnyGitRepository(@TempDir Path workspace) {
        assertDoesNotThrow(() -> new UncontestedRoot(workspace).verified());
    }

    @Test
    @SneakyThrows
    void stopsTheRunOnADirectoryAtTheFirstRefusedPath(@TempDir Path workspace) {
        repository(workspace);
        Files.createDirectory(workspace.resolve(DIRECTORY_PATH));
        assertTrue(refusalFrom(workspace).contains(DIRECTORY_PATH));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOnARegularFileAtTheSecondRefusedPath(@TempDir Path workspace) {
        repository(workspace);
        Files.writeString(workspace.resolve(FILE_PATH), "StylesPath = styles\n");
        assertTrue(refusalFrom(workspace).contains(FILE_PATH));
    }

    /*
     * The refused paths are named the way they are ordinarily written, but what occupies them decides
     * nothing. Either name is refused as a directory and as a regular file alike, so the same content
     * cannot come back under the other form.
     */
    @Test
    @SneakyThrows
    void stopsTheRunWhicheverFileTypeOccupiesARefusedPath(@TempDir Path workspace) {
        repository(workspace);
        Files.writeString(workspace.resolve(DIRECTORY_PATH), "");
        assertTrue(refusalFrom(workspace).contains(DIRECTORY_PATH));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOnADirectoryAtTheSecondRefusedPath(@TempDir Path workspace) {
        repository(workspace);
        Files.createDirectory(workspace.resolve(FILE_PATH));
        assertTrue(refusalFrom(workspace).contains(FILE_PATH));
    }

    /*
     * The link is not followed, so it is refused for standing at the path rather than for what stands
     * at its far end. It is written to point at nothing, which is the reading a link that was followed
     * would answer as an unoccupied path.
     */
    @Test
    @SneakyThrows
    void stopsTheRunOnASymbolicLinkAtARefusedPathThatPointsAtNothing(@TempDir Path workspace) {
        repository(workspace);
        Files.createSymbolicLink(
            workspace.resolve(DIRECTORY_PATH), workspace.resolve("no-such-directory")
        );
        String diagnostic = refusalFrom(workspace);
        assertTrue(diagnostic.contains(DIRECTORY_PATH), diagnostic);
        assertFalse(diagnostic.contains("path safety"), diagnostic);
    }

    /*
     * The path is named as it is written under the root, which is the name the author would remove,
     * rather than as the absolute path adocent happened to resolve it to.
     */
    @Test
    @SneakyThrows
    void namesTheRefusedPathAsItIsWrittenUnderTheRoot(@TempDir Path workspace) {
        repository(workspace);
        Files.createDirectory(workspace.resolve(DIRECTORY_PATH));
        assertFalse(refusalFrom(workspace).contains(workspace.toString()));
    }

    @Test
    @SneakyThrows
    void findsTheRefusedPathFromADirectoryBelowTheRoot(@TempDir Path workspace) {
        repository(workspace);
        Files.createDirectory(workspace.resolve(DIRECTORY_PATH));
        Path below = Files.createDirectories(workspace.resolve("documentation").resolve("guides"));
        assertTrue(refusalFrom(below).contains(DIRECTORY_PATH));
    }

    /*
     * A root carrying both paths is answered for by the first of them every time, so the diagnostic a
     * given repository produces does not depend on the order a directory listing happened to give.
     */
    @Test
    @SneakyThrows
    void namesTheFirstRefusedPathWhenTheRootCarriesBoth(@TempDir Path workspace) {
        repository(workspace);
        Files.createDirectory(workspace.resolve(DIRECTORY_PATH));
        Files.writeString(workspace.resolve(FILE_PATH), "");
        String diagnostic = refusalFrom(workspace);
        assertTrue(diagnostic.contains(DIRECTORY_PATH), diagnostic);
        assertFalse(diagnostic.contains(FILE_PATH), diagnostic);
    }

    private static String refusalFrom(Path start) {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new UncontestedRoot(start).verified()
        );
        return Optional.ofNullable(failure.getMessage()).orElse("");
    }

    @SneakyThrows
    private static void repository(Path workspace) {
        Files.createDirectory(workspace.resolve(".git"));
    }
}
