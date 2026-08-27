package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VersionCommandTest {

    private static final String VERSION = "version";

    private static final String ABSENT = "/container/no-such-reference.txt";

    @Test
    void writesTheJarVersionAndThenTheRuntimeImageThatVersionNames(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(VERSION);
        List<String> written = outcome.output().lines().toList();
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(2, written.size(), outcome.output());
        assertTrue(written.getFirst().matches("\\d+\\.\\d+\\.\\d+(-\\S+)?"), outcome.output());
        assertTrue(
            written.getLast().matches("ghcr\\.io/ciechanowiec/adocent@sha256:[0-9a-f]{64}"),
            outcome.output()
        );
    }

    @Test
    void reportsOutsideAnInitializedRepositoryAsWell(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(VERSION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    @Test
    void writesTheVersionAloneWhereNoRuntimeImageIsLeftToName(@TempDir Path workspace) {
        ByteArrayOutputStream produced = new ByteArrayOutputStream();
        ByteArrayOutputStream reported = new ByteArrayOutputStream();
        ProjectEnvironment environment = new ProjectEnvironment(
            new ConsoleStreams(
                new PrintStream(produced, true, StandardCharsets.UTF_8),
                new PrintStream(reported, true, StandardCharsets.UTF_8)
            ),
            workspace
        );
        VersionRequest request = new VersionRequest(new RuntimeImageReference(ABSENT));
        assertEquals(ExitCode.COMPLETED, request.performedIn(environment));
        assertEquals(1, produced.toString(StandardCharsets.UTF_8).lines().count());
        assertEquals(VERSION, request.description());
    }
}
