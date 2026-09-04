package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    private static final String HOST = "/container/host-reference.txt";

    private static final String UNPUBLISHED = "/container/unpublished-reference.txt";

    private static final String LOCAL = "/container/local-reference.txt";

    private static final String PLACEHOLDER_DIGEST = "0".repeat(64);

    @Test
    void writesTheJarVersionAndThenTheRuntimeImageThatVersionNames(@TempDir Path workspace) {
        List<String> written = reported(workspace, HOST);
        assertEquals(2, written.size(), written.toString());
        assertTrue(written.getFirst().matches("\\d+\\.\\d+\\.\\d+(-\\S+)?"), written.toString());
        assertTrue(
            written.getLast().matches("ghcr\\.io/ciechanowiec/adocent@sha256:[0-9a-f]{64}"),
            written.toString()
        );
    }

    /*
     * The reference read here is the one the build really wrote into this copy of the JAR, so a
     * release reports its published image and a source build reports none. What neither may ever do
     * is report the placeholder, which would read as an image a reader could pull.
     */
    @Test
    void neverNamesTheImageAPlaceholderStandsFor(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(VERSION);
        List<String> written = outcome.output().lines().toList();
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(written.getFirst().matches("\\d+\\.\\d+\\.\\d+(-\\S+)?"), outcome.output());
        assertFalse(
            written.stream().anyMatch(line -> line.endsWith(PLACEHOLDER_DIGEST)), outcome.output()
        );
    }

    @Test
    void writesTheVersionAloneWhereTheBuildNamedNoPublishedImage(@TempDir Path workspace) {
        assertEquals(1, reported(workspace, UNPUBLISHED).size());
    }

    /*
     * A copy the installer built names the image it built, which exists and which a reader can ask
     * Docker about. Withholding it would leave the one report that says which image a command crosses
     * into saying nothing on the one copy whose image nothing else records.
     */
    @Test
    void writesTheImageAnInstallerBuiltBesideTheVersion(@TempDir Path workspace) {
        List<String> written = reported(workspace, LOCAL);
        assertEquals(2, written.size(), written.toString());
        assertTrue(written.getLast().matches("sha256:[0-9a-f]{64}"), written.toString());
    }

    @Test
    void reportsOutsideAnInitializedRepositoryAsWell(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(VERSION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    @Test
    void writesTheVersionAloneWhereNoRuntimeImageIsLeftToName(@TempDir Path workspace) {
        assertEquals(1, reported(workspace, ABSENT).size());
    }

    @Test
    void describesItselfByTheCommandItPerforms() {
        assertEquals(VERSION, new VersionRequest().description());
    }

    private static List<String> reported(Path workspace, String resource) {
        ByteArrayOutputStream produced = new ByteArrayOutputStream();
        ByteArrayOutputStream diagnosed = new ByteArrayOutputStream();
        ProjectEnvironment environment = new ProjectEnvironment(
            new ConsoleStreams(
                new PrintStream(produced, true, StandardCharsets.UTF_8),
                new PrintStream(diagnosed, true, StandardCharsets.UTF_8),
                false
            ),
            workspace
        );
        assertEquals(
            ExitCode.COMPLETED, new VersionRequest(new RuntimeImageReference(resource)).performedIn(environment)
        );
        return produced.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
