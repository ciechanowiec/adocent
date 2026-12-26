package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What the installer says about the adocent it found in place: the version an install replaced, and
 * the one a failed install put back.
 */
class InstallerReplacementReportTest {

    private static final String PRIOR_JAR = "the JAR this account was already running";

    @Test
    void namesTheVersionAnUpgradeReplaced(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        priorInstallationReporting(sandbox, "printf '%s\\n' '1.2.3'");
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(
            outcome.output().contains("Replaced adocent 1.2.3 with " + RecordingProgram.VERSION), outcome.output()
        );
    }

    @Test
    void saysWhenItReinstalledTheVersionAlreadyInPlace(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        sandbox.install(sandbox.elsewhere());
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Reinstalled adocent " + RecordingProgram.VERSION), outcome.output());
    }

    /*
     * Whatever a prior launcher answers is repeated on the reader's terminal, so an answer holding
     * anything a version is not spelt with, an escape included, is passed over as no answer.
     */
    @Test
    void repeatsNoPriorAnswerThatIsNotAVersion(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        priorInstallationReporting(sandbox, "printf '\\033[2Jcleared\\n'");
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(
            outcome.output().contains("Replaced the prior adocent with " + RecordingProgram.VERSION), outcome.output()
        );
        InstallerScene.assertPlain(outcome.output());
    }

    @Test
    void namesTheVersionItRestoredWhenTheInstalledLauncherDoesNotRun(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), InstallerScene.RELEASE_JAR);
        priorInstallationReporting(sandbox, "printf '%s\\n' '1.2.3'");
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertTrue(
            outcome.diagnostics().contains("Restored the prior adocent 1.2.3 JAR, libraries and launcher"),
            outcome.diagnostics()
        );
    }

    @Test
    void saysItRemovedWhatItPlacedWhenTheFirstInstallationFails(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 1);
        RecordingProgram.curl(sandbox.tools(), InstallerScene.RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertTrue(outcome.diagnostics().contains("Removed the partial installation"), outcome.diagnostics());
        assertFalse(outcome.diagnostics().contains("Restored"), outcome.diagnostics());
    }

    @SneakyThrows
    private static void priorInstallationReporting(InstallerSandbox sandbox, String answer) {
        Files.createDirectories(LabelledJar.librariesIn(sandbox));
        Files.write(sandbox.jar(), LabelledJar.carrying(PRIOR_JAR));
        InstallerScene.program(sandbox.binDirectory(), "adocent", "#!/bin/sh\n" + answer + "\n");
    }
}
