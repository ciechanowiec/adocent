package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * That a run started the way the launcher starts it finds the directory gone afterwards is proven by
 * the archive test that lints offline. What is read here is the choice of the directory, what the
 * arrangement hands the Ruby runtime and the shutdown hooks, and the removal itself.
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
        assertEquals("", System.getProperty(OwnedTemporaryDirectory.RUBY_PROPERTY, ""));
    }

    /*
     * The arrangement is given properties and a hook registry of its own, so the process the tests share
     * keeps its own. The removal reaches the registry unstarted, and running it here leaves only the
     * directory the Ruby runtime is pointed at.
     */
    @Test
    @SneakyThrows
    void arrangesTheRemovalForTheShutdownHooksAndPointsTheRubyRuntimeInside(@TempDir Path root) {
        Path owned = Files.createDirectories(root.resolve("adocent.run"));
        Path unpacked = Files.createDirectories(OwnedTemporaryDirectory.unpacked(owned));
        Files.writeString(owned.resolve("adocent-hosts-1.txt"), "");
        Properties properties = new Properties();
        List<Thread> hooks = new ArrayList<>();
        OwnedTemporaryDirectory.arranged(owned, properties, hooks::add);
        assertEquals(unpacked.toString(), properties.getProperty(OwnedTemporaryDirectory.RUBY_PROPERTY));
        assertEquals(List.of(Thread.State.NEW), hooks.stream().map(Thread::getState).toList());
        Thread removal = hooks.getFirst();
        removal.start();
        removal.join();
        try (Stream<Path> left = Files.list(owned)) {
            assertEquals(List.of(unpacked), left.toList());
        }
    }

    @Test
    void leavesTheRubyRuntimeADirectoryInsideTheOwnedOne(@TempDir Path directory) {
        assertEquals(directory, OwnedTemporaryDirectory.unpacked(directory).getParent());
    }

    /*
     * The Ruby runtime removes its own directory in a shutdown hook that runs at the same time as the
     * removal and fails if the directory is already gone, so the removal passes over it, and the owned
     * directory holding it stays until the deletions after the shutdown hooks.
     */
    @Test
    @SneakyThrows
    void leavesTheDirectoryOfTheRubyRuntimeToTheRubyRuntime(@TempDir Path root) {
        Path owned = Files.createDirectories(root.resolve("adocent.run"));
        Path ruby = Files.createDirectories(OwnedTemporaryDirectory.unpacked(owned).resolve("jruby-1"));
        Path library = Files.writeString(ruby.resolve("jruby1snakeyaml.jar"), "jar");
        Path loose = Files.writeString(owned.resolve("adocent-hosts-1.txt"), "");
        OwnedTemporaryDirectory.removed(owned);
        assertEquals(List.of(true, false), List.of(Files.exists(library), Files.exists(loose)));
    }

    /*
     * The directory of the Ruby runtime is all that stays of the owned one, so once the Ruby runtime
     * has emptied it, the deletions after the shutdown hooks remove both, the inner one first.
     */
    @Test
    @SneakyThrows
    void leavesNothingButTheDirectoryOfTheRubyRuntime(@TempDir Path root) {
        Path owned = Files.createDirectories(root.resolve("adocent.run"));
        Files.createDirectories(owned.resolve("onnxruntime-java1"));
        Files.writeString(owned.resolve("adocent-hosts-1.txt"), "");
        Path unpacked = Files.createDirectories(OwnedTemporaryDirectory.unpacked(owned));
        OwnedTemporaryDirectory.removed(owned);
        try (Stream<Path> left = Files.list(owned)) {
            assertEquals(List.of(unpacked), left.toList());
        }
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
