package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.host.HostSystem;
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
     * @return nothing when a launcher was found and opened the address, and otherwise the last line the
     *         launcher wrote on its error output, which is blank when it wrote none or none was found
     */
    Optional<String> unopened(String address) {
        return this.launchers().stream()
            .flatMap(launcher -> this.found(launcher).stream())
            .findFirst()
            .map(launcher -> ran(launcher, address))
            .orElse(Optional.of(""));
    }

    private Optional<Path> found(String launcher) {
        return Arrays.stream(this.searchPath().split(File.pathSeparator))
            .filter(directory -> !directory.isBlank())
            .map(directory -> Path.of(directory, launcher))
            .filter(candidate -> Files.isRegularFile(candidate) && Files.isExecutable(candidate))
            .findFirst();
    }

    /*
     * The error output goes to a file rather than a pipe, because the browser a launcher starts can
     * inherit it and outlive the run, and a pipe nobody drains any longer would stop that browser. A
     * launcher that cannot be started, or whose output cannot be read, said nothing that can be kept.
     */
    private static Optional<String> ran(Path launcher, String address) {
        return temporary().map(errors -> heard(launcher, address, errors)).orElse(Optional.of(""));
    }

    private static Optional<String> heard(Path launcher, String address, Path errors) {
        try {
            Process process = new ProcessBuilder(launcher.toString(), address)
                .redirectInput(ProcessBuilder.Redirect.from(new File(NO_INPUT)))
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(errors.toFile())
                .start();
            return succeeded(process) ? Optional.empty() : Optional.of(lastLine(Files.readAllLines(errors)));
        } catch (IOException _) {
            return Optional.of("");
        } finally {
            deleted(errors);
        }
    }

    private static Optional<Path> temporary() {
        try {
            return Optional.of(Files.createTempFile("adocent-browser-", ".txt"));
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private static String lastLine(List<String> said) {
        return said.reversed().stream()
            .map(String::strip)
            .filter(line -> !line.isEmpty())
            .findFirst()
            .orElse("");
    }

    /*
     * The file only ever held what one launcher said, and that is already read, so a file that cannot
     * be removed says nothing more.
     */
    private static void deleted(Path errors) {
        try {
            Files.deleteIfExists(errors);
        } catch (IOException _) {
            // What the launcher said is already read.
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
