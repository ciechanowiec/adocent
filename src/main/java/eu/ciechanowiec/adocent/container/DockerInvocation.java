package eu.ciechanowiec.adocent.container;

import java.util.List;
import java.util.stream.Stream;

/**
 * The exact argument vector adocent hands the Docker executable for a container command.
 *
 * <p>The vector is built rather than written, because every element of it carries a requirement. The
 * container is removed when it ends and keeps its standard input open, it reaches no network and
 * holds no Linux capability, it sees the project repository read-write and nothing else of the host
 * but the Git data a linked worktree or a submodule keeps elsewhere, read-only, and it starts in the
 * mounted repository. The image is named by the digest the JAR was built against, and
 * everything after it belongs to the command rather than to Docker.
 *
 * @param docker the Docker executable adocent calls
 * @param image  the runtime image the JAR was built against
 * @param system the operating system the host run sits on
 */
public record DockerInvocation(DockerCommand docker, RuntimeImage image, HostSystem system) {

    private static final String RUN = "run";

    private static final String REMOVE = "--rm";

    private static final String INTERACTIVE = "--interactive";

    private static final String NETWORK = "--network";

    private static final String NO_NETWORK = "none";

    private static final String CAPABILITY = "--cap-drop";

    private static final String EVERY_CAPABILITY = "ALL";

    private static final String MOUNT = "--mount";

    private static final String VARIABLE = "--env";

    private static final String WORKING_DIRECTORY = "--workdir";

    private static final String IDENTITY = "--user";

    /**
     * Builds the argument vector for one container command.
     *
     * @param run the container command together with the repository it works on
     * @return the complete argument vector, the Docker executable included
     */
    public List<String> argumentsFor(ContainerRun run) {
        return Stream.of(
            this.container(run),
            this.identity(run),
            List.of(this.image().reference()),
            run.arguments()
        ).flatMap(List::stream).toList();
    }

    private List<String> container(ContainerRun run) {
        return Stream.of(
            List.of(
                this.docker().executable(), RUN, REMOVE, INTERACTIVE, NETWORK, NO_NETWORK, CAPABILITY, EVERY_CAPABILITY
            ),
            run.mounts().stream().flatMap(mount -> Stream.of(MOUNT, mount.option())).toList(),
            run.environment().stream().flatMap(variable -> Stream.of(VARIABLE, variable)).toList(),
            List.of(WORKING_DIRECTORY, ContainerRun.WORKSPACE)
        ).flatMap(List::stream).toList();
    }

    private List<String> identity(ContainerRun run) {
        return RepositoryOwner.of(this.system(), run.mount())
            .map(owner -> List.of(IDENTITY, owner.option()))
            .orElseGet(List::of);
    }
}
