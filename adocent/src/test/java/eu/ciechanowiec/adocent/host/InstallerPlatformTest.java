package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/*
 * The installer accepts the platforms the text recognition the JAR carries runs on, and refuses every
 * other before it reads or writes anything. Each platform is the one the recorded java reports, spelt
 * as a Java runtime on it spells it.
 */
class InstallerPlatformTest {

    private static final String BANNER = "openjdk 25.0.1 2025-09-16";

    private static final String RELEASE_JAR = "the JAR of the latest release";

    @ParameterizedTest
    @CsvSource({"Mac OS X, aarch64", "Linux, amd64", "Linux, aarch64"})
    void installsOnEveryPlatformTheTextRecognitionRunsOn(String system, String processor, @TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.javaOn(sandbox.tools(), BANNER, system, processor);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
    }

    /*
     * A Java built for Intel processors reports the Intel architecture on a Mac with Apple Silicon as
     * well, and it is the Java that would load the text recognition, so that is what is refused.
     */
    @ParameterizedTest
    @CsvSource({"Mac OS X, x86_64", "Linux, ppc64le", "FreeBSD, amd64"})
    void refusesAJavaRunningOnAPlatformTheTextRecognitionCannotRunOn(
        String system, String processor, @TempDir Path root
    ) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.javaOn(sandbox.tools(), BANNER, system, processor);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertEquals(
            PlainInstallerText.refused(
                "adocent runs on macOS with Apple Silicon and on Linux on x64 or arm64, and the java on PATH runs on "
                    + "%s %s".formatted(system, processor),
                PlainInstallerText.NOTHING
            ),
            outcome.diagnostics()
        );
        assertFalse(Files.exists(sandbox.jar()));
    }
}
