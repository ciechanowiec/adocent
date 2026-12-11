package eu.ciechanowiec.adocent.cli.packaged;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A preview the archive serves on the host reads nothing outside the repository it shows and looks no
 * name up anywhere but in the hosts file the process names.
 *
 * <p>The archive is started as {@link TracedRun} starts it, the way the launcher does, and the preview
 * is rendered and linted by a worker in the same process, so one record covers both. The run finds Git
 * on its search path and nothing else there, so no program that opens a browser. The page is read
 * from the address the run prints, once the first update has rendered and its lint has ended, and the
 * run is then stopped the way a person stops it from the terminal, which lets it write its summary and
 * remove its temporary directory.
 */
class OfflineWatchIT {

    private static final String DOCUMENT = "README.adoc";

    private static final String WATCHED = "The watched paragraph is rendered in the process.";

    private static final Pattern ADDRESS = Pattern.compile("open (http://\\S+/) in one");

    private static final Duration PATIENCE = Duration.ofMinutes(2);

    @Test
    void servesThePreviewWithoutReadingOutsideTheRepository(
        @TempDir Path workspace, @TempDir Path tools
    ) {
        Path project = workspace.resolve("project");
        Outcome initialized = TracedRun.initialized(created(project));
        assertEquals(ExitCode.COMPLETED, initialized.code(), initialized.diagnostics());
        written(project);
        StringBuilder page = new StringBuilder();
        Traced watched = new TracedRun(workspace).traced(
            project, Map.of("PATH", searchPath(tools).toString()), running -> page.append(read(running)),
            CommandGrammar.WATCH, DOCUMENT
        );
        Outcome outcome = watched.outcome();
        assertEquals("", outcome.diagnostics());
        assertTrue(page.toString().contains(WATCHED), page.toString());
        assertTrue(outcome.output().contains("Stopped watching README.adoc after"), outcome.output());
        assertEquals(List.of(), watched.readInHome());
        assertEquals(List.of(), watched.readOutside());
        assertTrue(watched.readItsHostsFile());
        assertEquals(List.of(), watched.left());
    }

    /*
     * The page is read once the run has rendered the first update and linted it, and the run is stopped
     * however the reading turns out, so a reading that fails still leaves the record to read.
     */
    private static String read(LiveRun running) {
        try {
            awaited(() -> running.produced().contains("Lint found"), running);
            Matcher address = ADDRESS.matcher(running.produced());
            assertTrue(address.find(), running.produced());
            return page(address.group(1) + "README.html");
        } finally {
            running.stopped();
        }
    }

    @SneakyThrows
    private static String page(String address) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(
                HttpRequest.newBuilder(URI.create(address)).build(), HttpResponse.BodyHandlers.ofString()
            ).body();
        }
    }

    private static void awaited(BooleanSupplier condition, LiveRun running) {
        Instant deadline = Instant.now().plus(PATIENCE);
        while (!condition.getAsBoolean() && running.process().isAlive() && Instant.now().isBefore(deadline)) {
            Thread.onSpinWait();
        }
        assertTrue(condition.getAsBoolean(), running.produced());
    }

    /*
     * A directory holding Git alone, reached through a link to the Git the tests run with, which is what
     * the run finds on its search path.
     */
    @SneakyThrows
    private static Path searchPath(Path tools) {
        Path git = Arrays.stream(Optional.ofNullable(System.getenv("PATH")).orElse("").split(File.pathSeparator))
            .filter(directory -> !directory.isBlank())
            .map(directory -> Path.of(directory, "git"))
            .filter(candidate -> Files.isRegularFile(candidate) && Files.isExecutable(candidate))
            .findFirst()
            .orElseThrow();
        Files.createSymbolicLink(tools.resolve("git"), git.toRealPath());
        return tools;
    }

    @SneakyThrows
    private static Path created(Path directory) {
        return Files.createDirectories(directory);
    }

    @SneakyThrows
    private static void written(Path project) {
        String starter = Files.readString(project.resolve(DOCUMENT));
        String header = starter.substring(0, starter.indexOf("== Introduction"));
        Files.writeString(project.resolve(DOCUMENT), header + "== Watched Section\n\n" + WATCHED + "\n");
    }
}
