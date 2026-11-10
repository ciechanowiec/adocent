package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.GitDirectories;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * One container command together with the project repository it works on.
 *
 * <p>The repository is what the container sees of the host. It is mounted read-write at a fixed
 * place, which is also the container working directory, so every path the command names is restated
 * relative to that place before it crosses the boundary. Nothing else of the host is mounted: no
 * Docker socket, no credential store, and no home directory.
 *
 * <p>A linked worktree and a submodule keep their Git data outside the repository, which would leave
 * a container seeing only the repository unable to ask Git anything about it. For such a repository
 * the common Git directory is mounted as well, read-only and at a fixed place of its own, and Git
 * inside the container is told where its Git directory and work tree are. Git there takes no
 * optional lock, so no question it answers needs a write to the directory it may only read.
 *
 * @param mount   the project repository root, already past project path safety
 * @param command the public command to run inside the runtime image
 * @param git     where Git keeps the data of the repository on the host
 */
public record ContainerRun(SafePath mount, ContainerCommand command, GitDirectories git) {

    /**
     * The place inside the container where the project repository is mounted.
     */
    public static final String WORKSPACE = "/workspace";

    /**
     * The place inside the container where Git data kept outside the repository is mounted.
     */
    public static final String GIT_DATA = "/git-common";

    private static final String SEPARATOR = "/";

    /**
     * Prepares a run over a repository keeping its Git data in the {@code .git} directory of its root.
     *
     * @param mount   the project repository root, already past project path safety
     * @param command the public command to run inside the runtime image
     */
    public ContainerRun(SafePath mount, ContainerCommand command) {
        this(mount, command, GitDirectories.inRoot(mount.value()));
    }

    /**
     * Prepares a run over the given repository, applying project path safety to the mounted path and
     * asking the given Git where the data of a repository kept elsewhere lies.
     *
     * @param repository the project repository the container works on
     * @param command    the public command to run inside the runtime image
     * @param program    the Git on the host
     * @return the prepared run
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the repository root fails project
     *                                                         path safety, or Git can't say where it
     *                                                         keeps the data of the repository
     */
    public static ContainerRun of(ProjectRepository repository, ContainerCommand command, GitProgram program) {
        return new ContainerRun(
            repository.required(repository.root()), command, GitDirectories.of(repository, program)
        );
    }

    /**
     * Gives every host directory the container sees.
     *
     * @return the project repository, read-write at the fixed place, followed by the common Git
     *         directory, read-only, when the repository keeps its Git data elsewhere
     */
    public List<BindMount> mounts() {
        BindMount repository = new BindMount(this.mount().value(), WORKSPACE, false);
        return this.separated()
            ? List.of(repository, new BindMount(this.git().common(), GIT_DATA, true))
            : List.of(repository);
    }

    /**
     * Gives the variables the container is started with.
     *
     * @return where Git inside the container finds the Git directory and the work tree, and that it
     *         takes no optional lock, when the repository keeps its Git data elsewhere, and nothing
     *         otherwise
     */
    public List<String> environment() {
        String within = this.git().withinCommon().toString();
        String directory = within.isEmpty() ? GIT_DATA : GIT_DATA + SEPARATOR + within;
        return this.separated()
            ? List.of("GIT_DIR=" + directory, "GIT_WORK_TREE=" + WORKSPACE, "GIT_OPTIONAL_LOCKS=0")
            : List.of();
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

    private boolean separated() {
        return this.git().apartFrom(this.mount().value());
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
