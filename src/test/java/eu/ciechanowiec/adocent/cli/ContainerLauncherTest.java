package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerCommand;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.container.HostSystem;
import eu.ciechanowiec.adocent.container.RecordingDocker;
import eu.ciechanowiec.adocent.container.RuntimeImage;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The launcher is pointed at a real executable of the test's own, which the operating system starts
 * exactly as it would start the docker command. Nothing here needs a Docker daemon, and what the
 * executable writes down is what really crossed the process boundary.
 */
class ContainerLauncherTest {

    private static final String IMAGE = "ghcr.io/ciechanowiec/adocent@sha256:" + "0123456789abcdef".repeat(4);

    private static final HostSystem MAC_OS = new HostSystem("Mac OS X");

    private static final int CONTAINER_CODE = 1;

    private static final int KILLED = 137;

    private static final String ABSENT = "/nonexistent/docker-that-is-not-installed";

    private static final String LABEL = "Linting README.adoc";

    private static final String STOPPED_DAEMON = "Cannot connect to the Docker daemon at unix:///var/run/docker.sock";

    private static final String DENIED_SOCKET = "permission denied while trying to connect to the Docker daemon socket";

    private final ByteArrayOutputStream reported;

    private final ConsoleStreams streams;

    ContainerLauncherTest() {
        this.reported = new ByteArrayOutputStream();
        this.streams = new ConsoleStreams(
            new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
            new PrintStream(this.reported, true, StandardCharsets.UTF_8),
            false
        );
    }

    @Test
    void returnsTheContainerExitCodeUnchanged(@TempDir Path root, @TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        assertEquals(CONTAINER_CODE, this.launcher(docker.command()).started(run(root), LABEL).code());
    }

    @Test
    void handsTheDockerExecutableThePreflightAndThenTheWholeContainerVector(
        @TempDir Path root, @TempDir Path directory
    ) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        this.launcher(docker.command()).started(run(root), LABEL);
        assertEquals(
            List.of(
                "version", "--format", "{{.Server.Version}}",
                "run", "--rm", "--interactive",
                "--network", "none",
                "--cap-drop", "ALL",
                "--mount", "type=bind,\"source=" + root + "\",target=/workspace",
                "--workdir", "/workspace",
                IMAGE,
                "lint", "/workspace/README.adoc"
            ),
            docker.recorded()
        );
    }

    @Test
    void writesNothingToStandardErrorWhenDockerServesTheCommand(
        @TempDir Path root, @TempDir Path directory
    ) {
        RecordingDocker docker = RecordingDocker.serving(directory, CONTAINER_CODE);
        this.launcher(docker.command()).started(run(root), LABEL);
        assertEquals("", this.reported.toString(StandardCharsets.UTF_8));
    }

    @Test
    void returnsTheFailureExitCodeWhenTheDockerCommandIsMissing(@TempDir Path root) {
        int code = this.launcher(new DockerCommand(ABSENT)).started(run(root), LABEL).code();
        assertEquals(ExitCode.FAILED.code(), code);
        assertEquals(
            "The docker command is not available, so adocent cannot start the runtime image",
            this.reported.toString(StandardCharsets.UTF_8).strip()
        );
    }

    @Test
    void returnsTheFailureExitCodeWhenTheDaemonIsNotRunning(
        @TempDir Path root, @TempDir Path directory
    ) {
        RecordingDocker docker = RecordingDocker.refusing(directory, STOPPED_DAEMON);
        int code = this.launcher(docker.command()).started(run(root), LABEL).code();
        assertEquals(ExitCode.FAILED.code(), code);
        assertEquals(
            "The Docker daemon is not running, so adocent cannot start the runtime image",
            this.reported.toString(StandardCharsets.UTF_8).strip()
        );
    }

    @Test
    void returnsTheFailureExitCodeWhenTheAccountMayNotReachTheDockerSocket(
        @TempDir Path root, @TempDir Path directory
    ) {
        RecordingDocker docker = RecordingDocker.refusing(directory, DENIED_SOCKET);
        int code = this.launcher(docker.command()).started(run(root), LABEL).code();
        assertEquals(ExitCode.FAILED.code(), code);
        assertEquals(
            "The account may not access the Docker socket, so adocent cannot start the runtime image",
            this.reported.toString(StandardCharsets.UTF_8).strip()
        );
    }

    @Test
    void startsNoContainerWhenDockerCannotServeTheCommand(
        @TempDir Path root, @TempDir Path directory
    ) {
        RecordingDocker docker = RecordingDocker.refusing(directory, STOPPED_DAEMON);
        this.launcher(docker.command()).started(run(root), LABEL);
        assertEquals(List.of("version", "--format", "{{.Server.Version}}"), docker.recorded());
    }

    /*
     * A container the runtime kills never reaches the copy of adocent it carries, so nothing inside
     * writes a diagnostic and the code is the whole of what comes back. 137 is what an out-of-memory
     * kill returns, and the launcher is the last place that can still say what was read.
     */
    @Test
    void reportsAnExitCodeTheSchemeDoesNotCarry(@TempDir Path root, @TempDir Path directory) {
        RecordingDocker docker = RecordingDocker.serving(directory, KILLED);
        assertEquals(
            ExitCode.FAILED,
            ExitCode.of(this.launcher(docker.command()).started(run(root), LABEL).code())
        );
        assertEquals(
            "The container ended with the code 137, which adocent never returns, so the run did not "
                + "finish inside the runtime image",
            this.reported.toString(StandardCharsets.UTF_8).strip()
        );
    }

    private ContainerLauncher launcher(DockerCommand docker) {
        return new ContainerLauncher(
            new DockerInvocation(docker, new RuntimeImage(IMAGE), MAC_OS), this.streams
        );
    }

    private static ContainerRun run(Path root) {
        ContainerCommand command = new ContainerCommand(
            "lint", List.of(new SafePath(root.resolve("README.adoc"))), List.of()
        );
        return new ContainerRun(new SafePath(root), command);
    }
}
