package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The installer trains the startup cache through the launcher it has just installed, and an install
 * stands whether or not the training wrote a cache.
 */
class InstallerCacheTest {

    private static final String BANNER = "openjdk 25.0.1 2025-09-16";

    private static final String RELEASE_JAR = "the JAR of the latest release";

    @Test
    @SneakyThrows
    void trainsTheStartupCacheAndLeavesNoTrainingProjectBehind(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertEquals("cache", Files.readString(cache(sandbox)));
        assertTrue(outcome.output().contains("Trained the startup cache"), outcome.output());
        assertTrue(
            outcome.output().lines().anyMatch(line -> line.contains("adocent.aot") && line.endsWith("startup cache")),
            outcome.output()
        );
        try (Stream<Path> left = Files.list(sandbox.temporary())) {
            assertEquals(List.of(), left.toList());
        }
    }

    /*
     * A cache belongs to the JAR it was trained with, so the one an earlier install left is taken away
     * even where no new one takes its place. A launcher then starts without a cache rather than with
     * one that fits no longer.
     */
    @Test
    @SneakyThrows
    void installsWithoutACacheWhereNoneIsTrainedAndKeepsNoneOfTheLastInstall(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.javaTrainingNoCache(sandbox.tools(), BANNER);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        Files.createDirectories(cache(sandbox).getParent());
        Files.writeString(cache(sandbox), "the cache of the last install");
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertFalse(Files.exists(cache(sandbox)));
        assertTrue(outcome.output().contains("adocent starts without it"), outcome.output());
        assertEquals(RELEASE_JAR, LabelledJar.installedIn(sandbox));
    }

    private static Path cache(InstallerSandbox sandbox) {
        return sandbox.home().resolve(".local").resolve("share").resolve("adocent").resolve("adocent.aot");
    }
}
