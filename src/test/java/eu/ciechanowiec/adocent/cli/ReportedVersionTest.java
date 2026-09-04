package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What the version option of the root reports. The lines are read from the reporting itself as often
 * as from a run, because which of them a copy of adocent writes is decided by the image reference the
 * build compiled into it, and a test states the reference it means rather than inheriting the one
 * this build happened to write.
 */
class ReportedVersionTest {

    private static final String OPTION = "--version";

    private static final String ABSENT = "/container/no-such-reference.txt";

    private static final String HOST = "/container/host-reference.txt";

    private static final String UNPUBLISHED = "/container/unpublished-reference.txt";

    private static final String LOCAL = "/container/local-reference.txt";

    private static final String PLACEHOLDER_DIGEST = "0".repeat(64);

    private static final String SEMANTIC = "\\d+\\.\\d+\\.\\d+(-\\S+)?";

    @Test
    void writesTheJarVersionAndThenTheRuntimeImageThatVersionNames() {
        List<String> written = reported(HOST);
        assertEquals(2, written.size(), written.toString());
        assertTrue(written.getFirst().matches(SEMANTIC), written.toString());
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
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform(OPTION);
        List<String> written = outcome.output().lines().toList();
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(written.getFirst().matches(SEMANTIC), outcome.output());
        assertFalse(
            written.stream().anyMatch(line -> line.endsWith(PLACEHOLDER_DIGEST)), outcome.output()
        );
    }

    @Test
    void writesTheVersionAloneWhereTheBuildNamedNoPublishedImage() {
        assertEquals(1, reported(UNPUBLISHED).size());
    }

    /*
     * A copy the installer built names the image it built, which exists and which a reader can ask
     * Docker about. Withholding it would leave the one report that says which image a command crosses
     * into saying nothing on the one copy whose image nothing else records.
     */
    @Test
    void writesTheImageAnInstallerBuiltBesideTheVersion() {
        List<String> written = reported(LOCAL);
        assertEquals(2, written.size(), written.toString());
        assertTrue(written.getLast().matches("sha256:[0-9a-f]{64}"), written.toString());
    }

    @Test
    void reportsOutsideAnInitializedRepositoryAsWell(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    @Test
    void writesTheVersionAloneWhereNoRuntimeImageIsLeftToName() {
        assertEquals(1, reported(ABSENT).size());
    }

    private static List<String> reported(String resource) {
        return List.of(new ReportedVersion(new RuntimeImageReference(resource)).getVersion());
    }
}
