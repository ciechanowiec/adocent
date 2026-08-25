package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * Every call here goes to a real executable that the operating system starts, so what is proven is
 * what a process boundary really carried rather than what a stand-in reported.
 */
class DockerProcessTest {

    private static final int CONTAINER_CODE = 7;

    private static final int SUCCESS = 0;

    private static final int REFUSAL = 1;

    private static final String VERSION = "version";

    private static final String RUN = "run";

    private static final String ABSENT = "/nonexistent/docker-that-is-not-installed";

    @Test
    void keepsTheArgumentsItWasGivenWhenTheListItWasGivenChangesAfterwards() {
        List<String> given = new ArrayList<>(List.of("docker", VERSION));
        DockerProcess call = new DockerProcess(given);
        given.clear();
        assertEquals(List.of("docker", VERSION), call.arguments());
    }

    @Test
    void handsOutNoArgumentListACallerCanChange() {
        List<String> handed = new DockerProcess(List.of("docker")).arguments();
        assertThrows(UnsupportedOperationException.class, handed::clear);
    }

    @Test
    void readsWhatAWatchedCallSaidAndTheCodeItReturned(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        DockerReport report = new DockerProcess(List.of(docker.executable().toString(), VERSION))
            .watched()
            .orElseThrow();
        assertEquals(SUCCESS, report.code());
        assertEquals("99.9.9", report.text().strip());
    }

    @Test
    void readsWhatARefusedCallSaidOnStandardErrorAsWell(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.refusing(directory, "permission denied");
        DockerReport report = new DockerProcess(List.of(docker.executable().toString(), VERSION))
            .watched()
            .orElseThrow();
        assertEquals(REFUSAL, report.code());
        assertEquals("permission denied", report.text().strip());
    }

    @Test
    void handsTheWatchedCallTheArgumentsItWasGiven(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        new DockerProcess(List.of(docker.executable().toString(), VERSION, "--format")).watched();
        assertEquals(List.of(VERSION, "--format"), docker.recorded());
    }

    @Test
    void answersThatAWatchedCallCannotBeMadeAtAllWhenTheExecutableIsMissing() {
        assertEquals(Optional.empty(), new DockerProcess(List.of(ABSENT, VERSION)).watched());
    }

    @Test
    void returnsTheExitCodeOfAPassedThroughCallUnchanged(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        DockerProcess call = new DockerProcess(List.of(docker.executable().toString(), RUN));
        assertEquals(CONTAINER_CODE, call.passedThrough());
    }

    @Test
    void reportsAPassedThroughCallThatCannotBeStarted() {
        DockerProcess call = new DockerProcess(List.of(ABSENT, RUN));
        FailedRunException failure = assertThrows(FailedRunException.class, call::passedThrough);
        assertEquals("The Docker call could not be started", failure.getMessage());
    }

    @Test
    void callsTheExecutableWithoutACommandShell(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        String unexpanded = "*; echo injected";
        new DockerProcess(List.of(docker.executable().toString(), RUN, unexpanded)).passedThrough();
        assertTrue(docker.recorded().contains(unexpanded));
    }
}
