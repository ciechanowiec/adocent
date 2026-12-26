package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.HostSystem;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Optional;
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

    private static final String XDG_OPEN = "xdg-open";

    @Test
    void opensWithOpenOnMacOs() {
        assertEquals(List.of("open"), BrowserOpening.of(new HostSystem("Mac OS X")).launchers());
    }

    @Test
    void opensWithTheLaunchersOfWindowsSubsystemForLinuxAndOfLinuxElsewhere() {
        assertEquals(List.of("wslview", XDG_OPEN), BrowserOpening.of(new HostSystem("Linux")).launchers());
    }

    @Test
    @SneakyThrows
    void handsTheAddressToTheFirstLauncherFoundOnTheSearchPath(@TempDir Path empty, @TempDir Path directory) {
        Path recording = directory.resolve("recording.txt");
        launcher(directory, "printf '%s\\n' \"$@\" > " + recording + "\nexit 0");
        String searchPath = empty + File.pathSeparator + File.pathSeparator + directory;
        assertEquals(
            Optional.empty(), new BrowserOpening(List.of("wslview", XDG_OPEN), searchPath).unopened(ADDRESS)
        );
        assertEquals(ADDRESS + "\n", Files.readString(recording));
    }

    @Test
    void opensNothingWhenNoLauncherIsFound(@TempDir Path empty) {
        assertEquals(
            Optional.of(""), new BrowserOpening(List.of("wslview", XDG_OPEN), empty.toString()).unopened(ADDRESS)
        );
    }

    @Test
    void readsALauncherThatFailedAsNoBrowserOpening(@TempDir Path directory) {
        launcher(directory, "exit 3");
        assertEquals(Optional.of(""), new BrowserOpening(List.of(XDG_OPEN), directory.toString()).unopened(ADDRESS));
    }

    @Test
    void keepsTheLastLineAFailedLauncherSaid(@TempDir Path directory) {
        launcher(directory, "echo 'looking for a browser' >&2\necho 'no method available' >&2\necho >&2\nexit 3");
        assertEquals(
            Optional.of("no method available"),
            new BrowserOpening(List.of(XDG_OPEN), directory.toString()).unopened(ADDRESS)
        );
    }

    @Test
    void keepsNothingALauncherThatOpenedSaid(@TempDir Path directory) {
        launcher(directory, "echo 'opening in the running browser' >&2\nexit 0");
        assertEquals(Optional.empty(), new BrowserOpening(List.of(XDG_OPEN), directory.toString()).unopened(ADDRESS));
    }

    @SneakyThrows
    private static void launcher(Path directory, String body) {
        Path launcher = directory.resolve(XDG_OPEN);
        Files.writeString(launcher, "#!/bin/sh\n" + body + "\n");
        Files.setPosixFilePermissions(launcher, PosixFilePermissions.fromString("rwx------"));
    }
}
