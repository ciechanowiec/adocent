package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The removal a run arranges as it starts is proven by the archive test that lints offline, which
 * starts the archive the way the launcher does and finds the directory gone afterwards. What is read
 * here is the choice of the directory and the removal itself.
 */
class OwnedTemporaryDirectoryTest {

    @Test
    void ownsTheTemporaryDirectoryTheLauncherDeclared(@TempDir Path directory) {
        assertEquals(
            Optional.of(directory), OwnedTemporaryDirectory.owned(directory.toString(), directory.toString())
        );
    }

    @Test
    void ownsNoDirectoryWhereNoneWasDeclared(@TempDir Path directory) {
        assertEquals(Optional.empty(), OwnedTemporaryDirectory.owned("", directory.toString()));
    }

    /*
     * A run started with a declaration naming another directory than its temporary one was not started
     * by the launcher, and the directory it was handed is not one to remove.
     */
    @Test
    void ownsNoDirectoryOtherThanTheTemporaryOne(@TempDir Path directory) {
        Path other = directory.resolve("other");
        assertEquals(Optional.empty(), OwnedTemporaryDirectory.owned(other.toString(), directory.toString()));
    }

    /*
     * The tests run in a process the launcher did not start, so no removal is arranged for the
     * temporary directory every test shares.
     */
    @Test
    void arrangesNothingForARunTheLauncherDidNotStart() {
        assertEquals("", System.getProperty(OwnedTemporaryDirectory.PROPERTY, ""));
        OwnedTemporaryDirectory.removedOnExit();
        assertTrue(Files.isDirectory(Path.of(System.getProperty("java.io.tmpdir"))));
    }

    /*
     * The work is run here rather than as the process ends, which is when the run would run it, so
     * the temporary directory the tests share is never what it removes.
     */
    @Test
    @SneakyThrows
    void removesTheOwnedDirectoryWhenItsRemovalRuns(@TempDir Path root) {
        Path owned = Files.createDirectories(root.resolve("adocent.run"));
        Files.writeString(owned.resolve("adocent-hosts-1.txt"), "");
        Thread removal = OwnedTemporaryDirectory.removal(owned.toString(), owned.toString()).orElseThrow();
        removal.start();
        removal.join();
        assertFalse(Files.exists(owned));
    }

    @Test
    @SneakyThrows
    void removesTheDirectoryWithEverythingInIt(@TempDir Path root) {
        Path owned = Files.createDirectories(root.resolve("adocent.run"));
        Path unpacked = Files.createDirectories(owned.resolve("onnxruntime-java1").resolve("nested"));
        Files.writeString(unpacked.resolve("library.dylib"), "native");
        Files.writeString(owned.resolve("adocent-hosts-1.txt"), "");
        OwnedTemporaryDirectory.removed(owned);
        assertFalse(Files.exists(owned));
        assertTrue(Files.exists(root));
    }

    /*
     * A directory that cannot be read is left, and so is the directory holding it, while everything
     * beside them is removed. Its permissions are given back afterwards, so the test can clean up.
     */
    @Test
    @SneakyThrows
    void removesEverythingButWhatCannotBeRemoved(@TempDir Path root) {
        Path owned = Files.createDirectories(root.resolve("adocent.run"));
        Path locked = Files.createDirectories(owned.resolve("locked"));
        Files.writeString(locked.resolve("held.txt"), "held");
        Path loose = Files.writeString(owned.resolve("loose.txt"), "loose");
        Files.setPosixFilePermissions(locked, Set.of());
        try {
            OwnedTemporaryDirectory.removed(owned);
            assertEquals(List.of(true, false), List.of(Files.exists(locked), Files.exists(loose)));
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
        }
    }

    @Test
    void leavesAlreadyRemovedDirectoryAlone(@TempDir Path root) {
        Path gone = root.resolve("gone");
        OwnedTemporaryDirectory.removed(gone);
        assertFalse(Files.exists(gone));
    }
}
