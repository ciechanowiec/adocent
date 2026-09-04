package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The version a configuration file declares, read over the commands rather than over the check. Which
 * commands the declaration reaches is what the reading is about: the commands that read configuration
 * stop, and the commands that answer about adocent itself keep answering, because a repository whose
 * configuration file is written for another adocent is exactly the repository whose owner needs the
 * version reported and the initialization run.
 */
class VersionDeclarationTest {

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String DOCUMENT = "README.adoc";

    private static final String DECLARED = "0.0.0";

    @Test
    @SneakyThrows
    void refusesToLintOverAConfigurationWrittenForAnotherAdocent(@TempDir Path workspace) {
        CommandRun run = mismatched(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("lint", DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(DECLARED), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void refusesToWriteTheRegistryOverAConfigurationWrittenForAnotherAdocent(
        @TempDir Path workspace
    ) {
        Outcome outcome = mismatched(workspace).perform("rules");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(DECLARED), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void refusesToConvertOverAConfigurationWrittenForAnotherAdocent(@TempDir Path workspace) {
        CommandRun run = mismatched(workspace);
        run.document(DOCUMENT);
        Outcome outcome = run.perform("convert", DOCUMENT, "--to", "html");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(DECLARED), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void leavesEveryCommandThatReadsNoConfigurationStanding(@TempDir Path workspace) {
        CommandRun run = mismatched(workspace);
        assertEquals(ExitCode.COMPLETED, run.perform("--version").code());
        assertEquals(ExitCode.COMPLETED, run.perform("rule", "api").code());
        assertEquals(ExitCode.COMPLETED, run.perform("init").code());
        assertEquals(ExitCode.COMPLETED, run.perform("rule", "create", "PartyNaming").code());
        assertEquals(ExitCode.COMPLETED, run.perform("lint", "--help").code());
    }

    /*
     * The initialization is run first, so that the repository holds every controlled file and the only
     * thing left standing against it is the declaration the configuration file is then overwritten
     * with. The configuration file is an initialized one, which a later initialization leaves alone.
     */
    @SneakyThrows
    private static CommandRun mismatched(Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        Files.writeString(
            workspace.resolve(CONFIGURATION), "version: %s%nrules: {}%n".formatted(DECLARED)
        );
        return run;
    }
}
