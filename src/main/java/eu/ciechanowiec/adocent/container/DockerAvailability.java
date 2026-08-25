package eu.ciechanowiec.adocent.container;

import java.util.List;
import java.util.Optional;

/**
 * Whether Docker can serve a container command at all.
 *
 * <p>Three things stop a container command before it starts: the executable is not on the host, the
 * daemon behind it is not running, or the account may not reach the Docker socket. All three end the
 * run the same way, and all three are found by one preflight that asks the daemon for its version.
 * Asking first is what keeps the three apart from the container's own exit code, which adocent
 * returns unchanged and must never invent.
 *
 * @param docker the Docker executable adocent calls
 */
public record DockerAvailability(DockerCommand docker) {

    private static final String VERSION = "version";

    private static final String FORMAT = "--format";

    private static final String SERVER = "{{.Server.Version}}";

    private static final String MISSING
        = "The docker command is not available, so adocent cannot start the runtime image";

    private static final String STOPPED = "The Docker daemon is not running, so adocent cannot start the runtime image";

    private static final String DENIED
        = "The account may not access the Docker socket, so adocent cannot start the runtime image";

    /**
     * Says what stops Docker from serving a container command, when something does.
     *
     * @return the one diagnostic naming what stops the run, or an empty result when Docker can serve
     *         the command
     */
    public Optional<String> obstruction() {
        return new DockerProcess(this.preflight()).watched()
            .map(DockerAvailability::refusal)
            .orElseGet(() -> Optional.of(MISSING));
    }

    private static Optional<String> refusal(DockerReport report) {
        if (report.successful()) {
            return Optional.empty();
        }
        return Optional.of(report.denied() ? DENIED : STOPPED);
    }

    private List<String> preflight() {
        return List.of(this.docker().executable(), VERSION, FORMAT, SERVER);
    }
}
