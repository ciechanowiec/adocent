package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    private static final String RESTORED = "The prior adocent JAR and launcher were put back.";

    @Test
    void refusesWhenNoJavaIsOnPath(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals("adocent needs Java 25, and no java is on PATH\n", outcome.diagnostics());
        assertFalse(Files.exists(sandbox.jar()));
    }

    @Test
    void refusesWhenTheJavaOnPathIsNotJavaTwentyFive(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), "openjdk 17.0.9 2023-10-17", 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals("adocent needs Java 25, and the java on PATH is Java 17\n", outcome.diagnostics());
        assertFalse(Files.exists(sandbox.jar()));
    }

    @Test
    void refusesWhenTheJavaOnPathReportsNoVersion(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), "a runtime that names no version", 0);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals("adocent needs Java 25, and the java on PATH reports no version\n", outcome.diagnostics());
    }

    @Test
    void refusesWhenNothingOnPathCanDownloadTheJar(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 0);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals("adocent needs curl to download the adocent JAR, and it is not on PATH\n", outcome.diagnostics());
        assertFalse(Files.exists(sandbox.jar()));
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
        assertEquals(PRIOR_JAR, Files.readString(sandbox.jar()));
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
        assertEquals(PRIOR_JAR, Files.readString(sandbox.jar()));
        assertEquals(PRIOR_LAUNCHER, Files.readString(sandbox.launcher()));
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
                List.of("adocent", "adocent.jar"),
                left.map(Path::getFileName).map(Path::toString).sorted().toList()
            );
        }
    }

    @Test
    void leavesTheAccountWithNoAdocentWhenTheFirstInstallationFails(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertFalse(Files.exists(sandbox.jar()));
        assertFalse(Files.exists(sandbox.launcher()));
    }

    @SneakyThrows
    private static void priorInstallation(InstallerSandbox sandbox) {
        Files.createDirectories(sandbox.binDirectory());
        Files.writeString(sandbox.jar(), PRIOR_JAR);
        Files.writeString(sandbox.launcher(), PRIOR_LAUNCHER);
        Files.setPosixFilePermissions(sandbox.launcher(), PosixFilePermissions.fromString("rwxr-xr-x"));
    }
}
