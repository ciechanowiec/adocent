package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DockerReportTest {

    private static final int SUCCESS = 0;

    private static final int REFUSAL = 1;

    @Test
    void countsTheSuccessExitCodeAsSuccess() {
        assertTrue(new DockerReport(SUCCESS, "29.5.2\n").successful());
    }

    @Test
    void countsAnyOtherExitCodeAsRefusal() {
        assertFalse(new DockerReport(REFUSAL, "").successful());
    }

    @Test
    void readsADenialOfTheDockerSocketOutOfWhatDockerSaid() {
        assertTrue(
            new DockerReport(
                REFUSAL,
                "permission denied while trying to connect to the Docker daemon socket"
            ).denied()
        );
    }

    @Test
    void readsADenialWhateverTheCaseItWasWrittenIn() {
        assertTrue(new DockerReport(REFUSAL, "Permission Denied").denied());
    }

    @Test
    void readsNoDenialOutOfADaemonThatIsNotRunning() {
        assertFalse(
            new DockerReport(REFUSAL, "Cannot connect to the Docker daemon at unix:///var/run/docker.sock")
                .denied()
        );
    }
}
