package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.HostSystem;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * Every launcher here is a real executable of the test's own, which the operating system starts the
 * way it starts a launcher of the host, so what it writes down is what really crossed the process
 * boundary and no browser opens anywhere.
 */
class BrowserOpeningTest {

    private static final String ADDRESS = "http://127.0.0.1:53817/";

    @Test
    void opensWithOpenOnMacOs() {
        assertEquals(List.of("open"), BrowserOpening.of(new HostSystem("Mac OS X")).launchers());
    }

    @Test
    void opensWithTheLaunchersOfWindowsSubsystemForLinuxAndOfLinuxElsewhere() {
        assertEquals(List.of("wslview", "xdg-open"), BrowserOpening.of(new HostSystem("Linux")).launchers());
    }

    @Test
    @SneakyThrows
    void handsTheAddressToTheFirstLauncherFoundOnTheSearchPath(@TempDir Path empty, @TempDir Path directory) {
        Path recording = directory.resolve("recording.txt");
        launcher(directory, "printf '%s\\n' \"$@\" > " + recording + "\nexit 0");
        String searchPath = empty + File.pathSeparator + File.pathSeparator + directory;
        assertTrue(new BrowserOpening(List.of("wslview", "xdg-open"), searchPath).opened(ADDRESS));
        assertEquals(ADDRESS + "\n", Files.readString(recording));
    }

    @Test
    void opensNothingWhenNoLauncherIsFound(@TempDir Path empty) {
        assertFalse(new BrowserOpening(List.of("wslview", "xdg-open"), empty.toString()).opened(ADDRESS));
    }

    @Test
    void readsALauncherThatFailedAsNoBrowserOpening(@TempDir Path directory) {
        launcher(directory, "exit 3");
        assertFalse(new BrowserOpening(List.of("xdg-open"), directory.toString()).opened(ADDRESS));
    }

    @SneakyThrows
    private static void launcher(Path directory, String body) {
        Path launcher = directory.resolve("xdg-open");
        Files.writeString(launcher, "#!/bin/sh\n" + body + "\n");
        Files.setPosixFilePermissions(launcher, PosixFilePermissions.fromString("rwx------"));
    }
}
