package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * Every call read here is a real operating-system process, including the one that never ends on its
 * own, so the interrupted wait is a wait that was really interrupted.
 */
class DockerCallTest {

    private static final int CONTAINER_CODE = 7;

    private static final String ENDLESS = "/bin/cat";

    @Test
    @SneakyThrows
    void readsEverythingTheCallWrote(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        Process started = new ProcessBuilder(docker.executable().toString(), "version").start();
        assertEquals("99.9.9", new DockerCall(started).said().strip());
    }

    @Test
    @SneakyThrows
    void reportsACallWhoseOutputCannotBeRead(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        Process started = new ProcessBuilder(docker.executable().toString(), "version").start();
        started.getInputStream().close();
        DockerCall call = new DockerCall(started);
        FailedRunException failure = assertThrows(FailedRunException.class, call::said);
        /*
         * The call records its arguments in the directory before it writes anything, and nothing here
         * waits for that write, so the test waits for the call to end before its directory is removed.
         */
        call.ended();
        assertEquals("Reading what Docker said failed", failure.getMessage());
    }

    @Test
    @SneakyThrows
    void returnsTheExitCodeTheCallEndedWith(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        Process started = new ProcessBuilder(docker.executable().toString(), "run").start();
        assertEquals(CONTAINER_CODE, new DockerCall(started).ended());
    }

    @Test
    @SneakyThrows
    void reportsAWaitThatWasInterruptedRatherThanReturningAnExitCode() {
        Process endless = new ProcessBuilder(ENDLESS).start();
        DockerCall call = new DockerCall(endless);
        Thread.currentThread().interrupt();
        FailedRunException failure = assertThrows(FailedRunException.class, call::ended);
        boolean restored = Thread.interrupted();
        endless.destroy();
        assertEquals("Waiting for the Docker call was interrupted", failure.getMessage());
        assertTrue(restored);
    }
}
