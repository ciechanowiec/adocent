package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What the version option of the root reports, read from the reporting itself and from a run.
 */
class ReportedVersionTest {

    private static final String OPTION = "--version";

    private static final String SEMANTIC = "\\d+\\.\\d+\\.\\d+(-\\S+)?";

    @Test
    void writesTheVersionTheJarWasBuiltAs() {
        assertEquals(List.of(new JarVersion().reported()), List.of(new ReportedVersion().getVersion()));
    }

    @Test
    void writesOneSemanticVersionLine(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(OPTION);
        List<String> written = outcome.output().lines().toList();
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(1, written.size(), outcome.output());
        assertTrue(written.getFirst().matches(SEMANTIC), outcome.output());
    }

    @Test
    void reportsOutsideAnInitializedRepositoryAsWell(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }
}
