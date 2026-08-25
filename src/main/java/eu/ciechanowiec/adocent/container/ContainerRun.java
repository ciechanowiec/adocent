package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * One container command together with the project repository it works on.
 *
 * <p>The repository is the only thing the container sees of the host. It is mounted read-write at a
 * fixed place, which is also the container working directory, so every path the command names is
 * restated relative to that place before it crosses the boundary. Nothing else is mounted: no Docker
 * socket, no credential store, and no home directory.
 *
 * @param mount   the project repository root, already past project path safety
 * @param command the public command to run inside the runtime image
 */
public record ContainerRun(SafePath mount, ContainerCommand command) {

    /**
     * The place inside the container where the project repository is mounted.
     */
    public static final String WORKSPACE = "/workspace";

    private static final String READ_WRITE = ":rw";

    private static final String SEPARATOR = "/";

    /**
     * Prepares a run over the given repository, applying project path safety to the mounted path.
     *
     * @param repository the project repository the container works on
     * @param command    the public command to run inside the runtime image
     * @return the prepared run
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the repository root fails project
     *                                                         path safety
     */
    public static ContainerRun of(ProjectRepository repository, ContainerCommand command) {
        return new ContainerRun(repository.required(repository.root()), command);
    }

    /**
     * Writes the mount the way the container run option spells it.
     *
     * @return the host path, the place it is mounted at, and the read-write mode
     */
    public String mountOption() {
        return this.mount().value() + ":" + WORKSPACE + READ_WRITE;
    }

    /**
     * States the command as the copy of adocent inside the container receives it.
     *
     * @return the command name, then every input path restated inside the container, then the
     *         remaining arguments
     */
    public List<String> arguments() {
        Stream<String> mounted = this.command().inputs().stream().map(this::inside);
        return Stream.concat(
            Stream.concat(Stream.of(this.command().name()), mounted),
            this.command().options().stream()
        ).toList();
    }

    /*
     * The host systems adocent supports are Linux, macOS, and Windows Subsystem for Linux, and all
     * three already separate path elements the way the container does, so the relative path needs no
     * translation beyond being placed under the mount.
     */
    private String inside(SafePath input) {
        Path relative = this.mount().value().relativize(input.value());
        String written = relative.toString();
        return written.isEmpty() ? WORKSPACE : WORKSPACE + SEPARATOR + written;
    }
}
