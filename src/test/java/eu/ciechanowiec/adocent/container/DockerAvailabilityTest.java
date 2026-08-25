package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DockerAvailabilityTest {

    private static final int SERVER_CODE = 0;

    private static final String STOPPED_DAEMON
        = "Cannot connect to the Docker daemon at unix:///var/run/docker.sock. Is the docker daemon running?";

    private static final String DENIED_SOCKET = "permission denied while trying to connect to the Docker daemon socket";

    @Test
    void findsNothingInTheWayWhenDockerAnswersThePreflight(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, SERVER_CODE);
        assertEquals(Optional.empty(), new DockerAvailability(docker.command()).obstruction());
    }

    @Test
    void asksTheDaemonForItsVersionAndNothingElse(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, SERVER_CODE);
        new DockerAvailability(docker.command()).obstruction();
        assertEquals(List.of("version", "--format", "{{.Server.Version}}"), docker.recorded());
    }

    @Test
    void reportsADockerCommandThatIsNotOnTheHost() {
        DockerCommand absent = new DockerCommand("/nonexistent/docker-that-is-not-installed");
        assertEquals(
            Optional.of(
                "The docker command is not available, so adocent cannot start the runtime image"
            ),
            new DockerAvailability(absent).obstruction()
        );
    }

    @Test
    void reportsADaemonThatIsNotRunning(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.refusing(directory, STOPPED_DAEMON);
        assertEquals(
            Optional.of(
                "The Docker daemon is not running, so adocent cannot start the runtime image"
            ),
            new DockerAvailability(docker.command()).obstruction()
        );
    }

    @Test
    void reportsAnAccountThatMayNotReachTheDockerSocket(@TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.refusing(directory, DENIED_SOCKET);
        assertEquals(
            Optional.of(
                "The account may not access the Docker socket, so adocent cannot start the runtime image"
            ),
            new DockerAvailability(docker.command()).obstruction()
        );
    }
}
