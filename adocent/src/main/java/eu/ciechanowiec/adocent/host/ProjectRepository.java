package eu.ciechanowiec.adocent.host;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * The writing project inside a Git repository: the documents and the configuration adocent governs.
 *
 * <p>The root is the directory of the project, found by ascending from a starting path until a
 * directory carries the {@code .adocent} entry. The search ends at the top directory of the Git
 * repository, which is the root when no directory below it carries that entry. One Git repository can
 * therefore hold several projects, and each path belongs to the nearest one above it. The entry alone
 * settles the root, whatever it holds, so a project that lost its configuration file is reported as
 * incomplete rather than governed by the settings of a project around it.
 *
 * <p>The top directory carries the Git marker, a {@code .git} directory in an ordinary clone and a
 * {@code .git} file in a linked worktree or a submodule, and both forms count. The file names Git data
 * kept outside the repository, which {@link GitDirectories} finds, so that the preview can watch that
 * data beside the project it shows.
 *
 * @param root the project root, absolute and normalized
 */
public record ProjectRepository(Path root) {

    private static final String GIT_MARKER = ".git";

    private static final String PROJECT_MARKER = ".adocent";

    /**
     * Finds the project that owns the given path.
     *
     * <p>The search starts at the path itself when it names an existing directory and at its parent
     * directory otherwise, which is what makes a document path and a directory path behave alike. It
     * then ascends one directory at a time and stops at the first directory carrying the project
     * marker, or at the top directory of the Git repository.
     *
     * @param start the path to search from, relative to the working directory when not absolute
     * @return the project owning the path, or an empty result when no ancestor carries the Git marker
     */
    public static Optional<ProjectRepository> discoveredFrom(Path start) {
        Path absolute = start.toAbsolutePath().normalize();
        Optional<Path> directory = Files.isDirectory(absolute)
            ? Optional.of(absolute)
            : Optional.ofNullable(absolute.getParent());
        return directory.flatMap(
            lowest -> topOf(lowest).map(top -> new ProjectRepository(nearestProject(lowest, top)))
        );
    }

    /**
     * Finds the project that owns the given path, or stops the run.
     *
     * @param start the path to search from, relative to the working directory when not absolute
     * @return the project owning the path
     * @throws FailedRunException when no ancestor of the path carries the Git marker
     */
    public static ProjectRepository requiredAt(Path start) {
        return discoveredFrom(start)
            .orElseThrow(
                () -> new FailedRunException(
                    ("The path %s does not belong to a Git repository. "
                        + "Run %s in the directory of the project").formatted(start, InitCommand.quoted())
                )
            );
    }

    /**
     * Gives the top directory of the Git repository this project stands in.
     *
     * <p>Git reports some paths relative to that directory whatever directory it is asked from. A
     * project whose Git repository is yet to be created becomes the top of it, so its root is given.
     *
     * @return the top directory, which is the root itself or a directory above it
     */
    public Path top() {
        return topOf(this.root()).orElse(this.root());
    }

    /**
     * Gives the instruction that puts the project files in order, naming where to follow it, because
     * the command works on the directory it is run in.
     *
     * @return the instruction, without a period at its end
     */
    public String remedy() {
        return "Run %s in %s".formatted(InitCommand.quoted(), ShownPath.here().of(this.root()));
    }

    /**
     * Finds the project around this one, whose files this project no longer belongs to.
     *
     * @return the nearest project above the root in the same Git repository, or an empty result when
     *         no directory between the root and the top of the repository is one
     */
    public Optional<ProjectRepository> enclosing() {
        return Optional.of(this.root())
            .filter(directory -> !directory.equals(this.top()))
            .map(Path::getParent)
            .flatMap(ProjectRepository::discoveredFrom)
            .filter(around -> carriesProject(around.root()));
    }

    /**
     * Says whether the root lies among the files Git or a project keeps for itself, where no project
     * can stand.
     *
     * @return whether a directory from the top of the Git repository down to the root is such a one
     */
    public boolean insideReservedDirectory() {
        return StreamSupport.stream(this.top().relativize(this.root()).spliterator(), false)
            .map(Path::toString)
            .anyMatch(name -> GIT_MARKER.equals(name) || PROJECT_MARKER.equals(name));
    }

    private static Optional<Path> topOf(Path directory) {
        return ascending(directory).filter(ProjectRepository::carriesGit).findFirst();
    }

    private static Path nearestProject(Path lowest, Path top) {
        return ascending(lowest).takeWhile(directory -> directory.startsWith(top))
            .filter(ProjectRepository::carriesProject)
            .findFirst()
            .orElse(top);
    }

    private static Stream<Path> ascending(Path directory) {
        return Stream.iterate(directory, Objects::nonNull, Path::getParent);
    }

    private static boolean carriesGit(Path directory) {
        Path marker = directory.resolve(GIT_MARKER);
        return Files.isDirectory(marker) || Files.isRegularFile(marker);
    }

    /*
     * A link is not followed, so a project directory replaced by one is refused by project path safety
     * instead of leaving its documents to the project around it.
     */
    private static boolean carriesProject(Path directory) {
        return Files.exists(directory.resolve(PROJECT_MARKER), LinkOption.NOFOLLOW_LINKS);
    }

    /**
     * Applies project path safety to a path this project is asked to read or write.
     *
     * <p>The candidate is made absolute and normalized first, so the path that reaches the file
     * system is the one this method inspected and no {@code ..} element survives to redirect it
     * afterwards. The normalized path then has to stay inside the root, and no component of it below
     * the top directory of the Git repository may be a symbolic link. The components above the root
     * count as well, because a link among them would let a project outside the repository pass for one
     * inside it. A component that does not exist yet cannot be a symbolic link, so a path adocent is
     * about to create is verified by the same rule as one it is about to read.
     *
     * @param candidate the path to verify, resolved against the working directory when not absolute
     * @return the verified path, or an empty result when the path leaves the project or passes through
     *         a symbolic link
     */
    public Optional<SafePath> verified(Path candidate) {
        return Optional.of(candidate.toAbsolutePath().normalize())
            .filter(path -> path.startsWith(this.root))
            .filter(this::freeOfSymbolicLinks)
            .map(SafePath::new);
    }

    /**
     * Applies project path safety to a path, or stops the run.
     *
     * @param candidate the path to verify, resolved against the working directory when not absolute
     * @return the verified path
     * @throws FailedRunException when the path leaves the project or passes through a symbolic link
     */
    public SafePath required(Path candidate) {
        return this.verified(candidate)
            .orElseThrow(
                () -> new FailedRunException(
                    ("Project path safety rejected %s, which leaves the project directory "
                        + "or passes through a symbolic link").formatted(candidate)
                )
            );
    }

    private boolean freeOfSymbolicLinks(Path path) {
        return componentsBelow(this.top(), path).noneMatch(Files::isSymbolicLink);
    }

    private static Stream<Path> componentsBelow(Path directory, Path path) {
        int depthOfDirectory = directory.getNameCount();
        return IntStream.range(depthOfDirectory, path.getNameCount())
            .mapToObj(depth -> path.subpath(depthOfDirectory, depth + 1))
            .map(directory::resolve);
    }
}
