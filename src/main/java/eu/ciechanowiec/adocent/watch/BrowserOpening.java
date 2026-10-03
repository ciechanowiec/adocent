package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.container.HostSystem;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Opening the preview address in the default browser of the host.
 *
 * <p>macOS opens an address with {@code open}. Windows Subsystem for Linux opens one in the browser of
 * Windows with {@code wslview}, and a Linux desktop opens one with {@code xdg-open}, so elsewhere the
 * first of those two found on the search path is called. A launcher still running after a while has
 * started a browser that stays in the foreground, which counts as the address opening.
 *
 * @param launchers  the programs that open an address, in the order they are tried
 * @param searchPath the directories a launcher is looked for in, separated the way the host separates
 *                   them
 */
public record BrowserOpening(List<String> launchers, String searchPath) {

    private static final long PATIENCE_SECONDS = 10;

    private static final String NO_INPUT = "/dev/null";

    /**
     * Copies the launchers so that the opening tries the ones it was given.
     */
    public BrowserOpening {
        launchers = List.copyOf(launchers);
    }

    /**
     * Reads how the given host system opens an address.
     *
     * @param system the host system
     * @return the opening, which looks for its launchers on the search path of the running process
     */
    public static BrowserOpening of(HostSystem system) {
        List<String> launchers = system.macOs() ? List.of("open") : List.of("wslview", "xdg-open");
        return new BrowserOpening(launchers, Optional.ofNullable(System.getenv("PATH")).orElse(""));
    }

    @Override
    public List<String> launchers() {
        return List.copyOf(this.launchers);
    }

    /**
     * Opens an address.
     *
     * @param address the address to open
     * @return whether a launcher was found and opened the address
     */
    boolean opened(String address) {
        return this.launchers().stream()
            .flatMap(launcher -> this.found(launcher).stream())
            .findFirst()
            .map(launcher -> ran(launcher, address))
            .orElse(false);
    }

    private Optional<Path> found(String launcher) {
        return Arrays.stream(this.searchPath().split(File.pathSeparator))
            .filter(directory -> !directory.isBlank())
            .map(directory -> Path.of(directory, launcher))
            .filter(candidate -> Files.isRegularFile(candidate) && Files.isExecutable(candidate))
            .findFirst();
    }

    private static boolean ran(Path launcher, String address) {
        return started(launcher, address).map(BrowserOpening::succeeded).orElse(false);
    }

    private static Optional<Process> started(Path launcher, String address) {
        try {
            return Optional.of(
                new ProcessBuilder(launcher.toString(), address)
                    .redirectInput(ProcessBuilder.Redirect.from(new File(NO_INPUT)))
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
            );
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private static boolean succeeded(Process process) {
        try {
            return !process.waitFor(Duration.ofSeconds(PATIENCE_SECONDS)) || process.exitValue() == 0;
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
