package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LintStructureCommandTest {

    private static final String DOCUMENT = "README.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"conversion", "sources", "visuals"})
    @SneakyThrows
    void acceptsEditedGitkeepFilesAndUnreferencedResourceContents(String directory, @TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.perform("init");
        Path resources = workspace.resolve(".adocent/resources").resolve(directory);
        Files.writeString(resources.resolve(".gitkeep"), "Keep this directory.\n");
        Files.createDirectories(resources.resolve("nested"));
        Files.writeString(resources.resolve("nested/anything.json"), "Not JSON.\n");
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"conversion", "sources", "visuals"})
    @SneakyThrows
    void rejectsAResourceDirectoryWithoutItsGitkeepFile(String directory, @TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.perform("init");
        Path keep = workspace.resolve(".adocent/resources").resolve(directory).resolve(".gitkeep");
        Files.delete(keep);
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.silentOnStandardOutput());
        assertTrue(outcome.diagnostics().contains(directory + "/.gitkeep"), outcome.diagnostics());
    }

    @Test
    void acceptsTheOptionalCache(@TempDir Path workspace) {
        CommandRun run = new CommandRun(workspace);
        run.perform("init");
        run.file(".adocent/cache/recognition/arbitrary/content");
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
    }
}
