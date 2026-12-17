package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstallerRefusalTest {

    private static final String BANNER = "openjdk 25.0.1 2025-09-16";

    private static final String RELEASE_JAR = "the JAR of the latest release";

    private static final String PRIOR_JAR = "the JAR this account was already running";

    private static final String PRIOR_LAUNCHER = "#!/bin/sh\nthe launcher this account was already running\n";

    private static final String PRIOR_LIBRARY = "the library this account was already running";

    private static final String RESTORED = "Restored the prior adocent JAR, libraries and launcher";

    private static final String RECORDED = RecordingProgram.digestOf(RELEASE_JAR);

    @Test
    void refusesWhenNoJavaIsOnPath(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused("adocent needs Java 25, and no java is on PATH", PlainInstallerText.NOTHING),
            outcome.diagnostics()
        );
        assertFalse(Files.exists(sandbox.jar()));
    }

    @Test
    void refusesWhenTheJavaOnPathIsNotJavaTwentyFive(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), "openjdk 17.0.9 2023-10-17", 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "adocent needs Java 25, and the java on PATH is Java 17",
                PlainInstallerText.found(sandbox.tools().resolve("java")),
                PlainInstallerText.NOTHING
            ),
            outcome.diagnostics()
        );
        assertFalse(Files.exists(sandbox.jar()));
    }

    @Test
    void refusesWhenTheJavaOnPathReportsNoVersion(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), "a runtime that names no version", 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "adocent needs Java 25, and the java on PATH reports no version",
                PlainInstallerText.found(sandbox.tools().resolve("java")),
                PlainInstallerText.NOTHING
            ),
            outcome.diagnostics()
        );
    }

    @Test
    void refusesWhenNothingOnPathCanDownloadTheJar(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "adocent needs curl to download the adocent JAR, and it is not on PATH", PlainInstallerText.NOTHING
            ),
            outcome.diagnostics()
        );
        assertFalse(Files.exists(sandbox.jar()));
    }

    /*
     * A download nothing was checked about is refused rather than installed. Whichever half of the
     * check is missing, the run stops before the prior pair is touched, because a JAR that is not the
     * one the release published is a JAR this account has no reason to start.
     */
    @Test
    @SneakyThrows
    void refusesADownloadedJarThatIsNotTheOneTheReleaseRecords(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), "a JAR the release never published", RECORDED);
        priorInstallation(sandbox);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "The downloaded adocent JAR has digest %s, and the release records %s".formatted(
                    RecordingProgram.digestOf("a JAR the release never published"), RECORDED
                ),
                PlainInstallerText.UNCHANGED
            ),
            outcome.diagnostics()
        );
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
    }

    @Test
    @SneakyThrows
    void refusesADownloadedJarTheReleaseRecordsNoDigestFor(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR, "");
        priorInstallation(sandbox);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "The latest GitHub Release records no digest for the adocent JAR", PlainInstallerText.UNCHANGED
            ),
            outcome.diagnostics()
        );
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
    }

    /*
     * A checkout that has built no JAR yet needs Maven to build one, so a source install without it is
     * refused before the prior pair is touched.
     */
    @Test
    @SneakyThrows
    void refusesASourceInstallThatMustBuildTheJarWithoutMaven(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        priorInstallation(sandbox);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepository());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "adocent needs mvn to build the adocent JAR from this source repository, and it is not on PATH",
                PlainInstallerText.UNCHANGED
            ),
            outcome.diagnostics()
        );
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
    }

    @Test
    @SneakyThrows
    void leavesThePriorInstallationUntouchedWhenItRefusesBeforeReplacingAnything(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), "openjdk 17.0.9 2023-10-17", 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        priorInstallation(sandbox);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertFalse(outcome.diagnostics().contains(RESTORED), outcome.diagnostics());
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(PRIOR_LAUNCHER, Files.readString(sandbox.launcher()));
    }

    @Test
    @SneakyThrows
    void putsThePriorJarAndLauncherBackWhenTheInstalledLauncherDoesNotRun(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        priorInstallation(sandbox);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertTrue(outcome.diagnostics().contains(RESTORED), outcome.diagnostics());
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(PRIOR_LAUNCHER, Files.readString(sandbox.launcher()));
    }

    @Test
    void putsThePriorLibrariesBackWhenTheInstalledLauncherDoesNotRun(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        priorInstallation(sandbox);
        sandbox.install(sandbox.elsewhere());
        assertEquals(PRIOR_LIBRARY, LabelledJar.unpackedIn(sandbox));
    }

    @Test
    @SneakyThrows
    void refusesWhenNothingOnPathCanUnpackTheLibrariesTheJarCarries(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        Files.delete(sandbox.tools().resolve("unzip"));
        priorInstallation(sandbox);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "adocent needs unzip to unpack the libraries the adocent JAR carries, and it is not on PATH",
                PlainInstallerText.UNCHANGED
            ),
            outcome.diagnostics()
        );
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(PRIOR_LIBRARY, LabelledJar.unpackedIn(sandbox));
    }

    @Test
    void refusesADownloadedFileThatHoldsNoLibrariesItCouldUnpack(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curlHanding(sandbox.tools(), "no archive at all".getBytes(StandardCharsets.UTF_8));
        priorInstallation(sandbox);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertTrue(
            outcome.diagnostics().contains("The libraries the adocent JAR carries could not be unpacked"),
            outcome.diagnostics()
        );
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(PRIOR_LIBRARY, LabelledJar.unpackedIn(sandbox));
    }

    @Test
    @SneakyThrows
    void leavesBehindNoStagedFileAndNoSetAsideFileOfItsOwn(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        priorInstallation(sandbox);
        sandbox.install(sandbox.elsewhere());
        try (Stream<Path> left = Files.list(sandbox.binDirectory())) {
            assertEquals(
                List.of("adocent", "adocent-lib", "adocent.jar"),
                left.map(Path::getFileName).map(Path::toString).sorted().toList()
            );
        }
    }

    /*
     * The window this covers is the replacement itself. Undoing reads what each rename recorded of
     * itself, and a rename that failed recorded nothing, so a first rename that fails leaves a run
     * with nothing to undo and the prior pair exactly where it stood. Reading the two files back is
     * the whole of the assertion: an undoing that acted on a backup it never made would have deleted
     * them and put nothing in their place, which is the opposite of what this script promises.
     */
    @Test
    @SneakyThrows
    void leavesThePriorJarAndLauncherInPlaceWhenTheReplacementItselfFails(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        priorInstallation(sandbox);
        RecordingProgram.refusedMove(sandbox.tools());
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(PRIOR_JAR, LabelledJar.installedIn(sandbox));
        assertEquals(PRIOR_LAUNCHER, Files.readString(sandbox.launcher()));
    }

    @Test
    void leavesTheAccountWithNoAdocentWhenTheFirstInstallationFails(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertFalse(Files.exists(sandbox.jar()));
        assertFalse(Files.exists(LabelledJar.librariesIn(sandbox)));
        assertFalse(Files.exists(sandbox.launcher()));
    }

    @SneakyThrows
    private static void priorInstallation(InstallerSandbox sandbox) {
        Files.createDirectories(LabelledJar.librariesIn(sandbox));
        Files.write(sandbox.jar(), LabelledJar.carrying(PRIOR_JAR));
        Files.writeString(LabelledJar.librariesIn(sandbox).resolve(LabelledJar.LIBRARY), PRIOR_LIBRARY);
        Files.writeString(sandbox.launcher(), PRIOR_LAUNCHER);
        Files.setPosixFilePermissions(sandbox.launcher(), PosixFilePermissions.fromString("rwxr-xr-x"));
    }
}
