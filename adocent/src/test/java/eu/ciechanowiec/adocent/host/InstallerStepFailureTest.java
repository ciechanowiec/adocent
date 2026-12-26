package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * How a step that runs another tool reports that tool failing.
 *
 * Behind a spinner, what a tool says is kept aside, because the next frame would erase it, and it is
 * shown below the refusal it explains. A plain run lets the tool speak as it goes and refuses after it.
 */
class InstallerStepFailureTest {

    private static final String MAVEN_FAILING = """
        #!/bin/sh
        printf '%s\\n' '[INFO] Building adocent' '[ERROR] the reason the build failed'
        printf '%s\\n' 'what Maven wrote to standard error' >&2
        exit 1
        """;

    private static final String CURL_FAILING = """
        #!/bin/sh
        printf '%s\\n' 'curl: (6) Could not resolve host: github.com' >&2
        exit 6
        """;

    private static final Pattern KEPT_LOG = Pattern.compile("Full log\\s+(\\S+)");

    /*
     * Behind a spinner, Maven writes to a log. A failed build shows the lines Maven marked as errors
     * and names the log, which outlives the run so that the reader can read the rest of it.
     */
    @Test
    @SneakyThrows
    void showsWhyADecoratedBuildFailedAndKeepsItsLog(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root, InstallerScene.SHELL, InstallerScene.FORCED);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        InstallerScene.program(sandbox.tools(), "mvn", MAVEN_FAILING);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepository());
        assertEquals(1, outcome.code());
        assertTrue(
            outcome.diagnostics().contains("Maven could not build adocent-standalone/target/adocent.jar"), outcome
                .diagnostics()
        );
        assertTrue(outcome.diagnostics().contains("[ERROR] the reason the build failed"), outcome.diagnostics());
        assertFalse(outcome.diagnostics().contains("[INFO] Building adocent"), outcome.diagnostics());
        assertFalse(outcome.output().contains("[INFO] Building adocent"), outcome.output());
        Matcher kept = KEPT_LOG.matcher(outcome.diagnostics().replaceAll("\u001b\\[[0-9;]*m", ""));
        assertTrue(kept.find(), outcome.diagnostics());
        Path log = Path.of(kept.group(1));
        assertTrue(log.startsWith(sandbox.temporary()), log.toString());
        assertTrue(Files.readString(log).contains("what Maven wrote to standard error"));
    }

    @Test
    void letsMavenSpeakForItselfWhenPlain(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        InstallerScene.program(sandbox.tools(), "mvn", MAVEN_FAILING);
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepository());
        assertEquals(1, outcome.code());
        assertTrue(outcome.output().contains("[INFO] Building adocent"), outcome.output());
        assertTrue(outcome.diagnostics().contains("what Maven wrote to standard error"), outcome.diagnostics());
        assertTrue(
            outcome.diagnostics().contains("Maven could not build adocent-standalone/target/adocent.jar"), outcome
                .diagnostics()
        );
        assertFalse(outcome.diagnostics().contains("Full log"), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void keepsNoBuildLogOfABuildThatSucceeded(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root, InstallerScene.SHELL, InstallerScene.FORCED);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        RecordingProgram.maven(sandbox.tools(), "the JAR this checkout builds");
        InstallerOutcome outcome = sandbox.install(sandbox.sourceRepository());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains("Built adocent-standalone/target/adocent.jar"), outcome.output());
        try (Stream<Path> left = Files.list(sandbox.temporary())) {
            assertEquals(List.of(), left.toList());
        }
    }

    @Test
    void showsWhatCurlSaidWhenADecoratedDownloadFails(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root, InstallerScene.SHELL, InstallerScene.FORCED);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        InstallerScene.program(sandbox.tools(), "curl", CURL_FAILING);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertTrue(
            outcome.diagnostics().contains("The adocent JAR of the latest GitHub Release could not be downloaded"),
            outcome.diagnostics()
        );
        assertTrue(outcome.diagnostics().contains("Could not resolve host: github.com"), outcome.diagnostics());
        assertFalse(outcome.output().contains("Could not resolve host"), outcome.output());
    }

    @Test
    void refusesAFailedDownloadBelowWhatCurlSaidWhenPlain(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.java(sandbox.tools(), InstallerScene.BANNER, 0);
        InstallerScene.program(sandbox.tools(), "curl", CURL_FAILING);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            "curl: (6) Could not resolve host: github.com\n" + PlainInstallerText.refused(
                "The adocent JAR of the latest GitHub Release could not be downloaded", PlainInstallerText.NOTHING
            ),
            outcome.diagnostics()
        );
    }
}
