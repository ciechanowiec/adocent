package eu.ciechanowiec.adocent.host;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The Git repository that holds the documents and the configuration adocent governs.
 *
 * <p>The root is the top directory of that repository, found by ascending from a starting path until
 * a directory carries the Git marker. The marker is a {@code .git} directory in an ordinary clone
 * and a {@code .git} file in a linked worktree or a submodule, and both forms count. The file names
 * Git data kept outside the repository, which {@link GitDirectories} finds, so that a container
 * command can be shown that data read-only beside the repository it works on.
 *
 * @param root the project repository root, absolute and normalized
 */
public record ProjectRepository(Path root) {

    private static final String GIT_MARKER = ".git";

    /**
     * Finds the repository that owns the given path.
     *
     * <p>The search starts at the path itself when it names an existing directory and at its parent
     * directory otherwise, which is what makes a document path and a directory path behave alike. It
     * then ascends one directory at a time and stops at the first directory carrying the Git marker.
     *
     * @param start the path to search from, relative to the working directory when not absolute
     * @return the repository owning the path, or an empty result when no ancestor carries the Git
     *         marker
     */
    public static Optional<ProjectRepository> discoveredFrom(Path start) {
        Path absolute = start.toAbsolutePath().normalize();
        Optional<Path> directory = Files.isDirectory(absolute)
            ? Optional.of(absolute)
            : Optional.ofNullable(absolute.getParent());
        return directory.flatMap(ProjectRepository::markedAt);
    }

    /**
     * Finds the repository that owns the given path, or stops the run.
     *
     * @param start the path to search from, relative to the working directory when not absolute
     * @return the repository owning the path
     * @throws FailedRunException when no ancestor of the path carries the Git marker
     */
    public static ProjectRepository requiredAt(Path start) {
        return discoveredFrom(start)
            .orElseThrow(
                () -> new FailedRunException(
                    "The path %s does not belong to a Git repository. Run 'adocent init'".formatted(start)
                )
            );
    }

    private static Optional<ProjectRepository> markedAt(Path directory) {
        Optional<ProjectRepository> here = marked(directory)
            ? Optional.of(new ProjectRepository(directory))
            : Optional.empty();
        return here.or(
            () -> Optional.ofNullable(directory.getParent()).flatMap(ProjectRepository::markedAt)
        );
    }

    private static boolean marked(Path directory) {
        Path marker = directory.resolve(GIT_MARKER);
        return Files.isDirectory(marker) || Files.isRegularFile(marker);
    }

    /**
     * Applies project path safety to a path this repository is asked to read or write.
     *
     * <p>The candidate is made absolute and normalized first, so the path that reaches the file
     * system is the one this method inspected and no {@code ..} element survives to redirect it
     * afterwards. The normalized path then has to stay inside the root, and no component of it below
     * the root may be a symbolic link. A component that does not exist yet cannot be a symbolic link,
     * so a path adocent is about to create is verified by the same rule as one it is about to read.
     *
     * @param candidate the path to verify, resolved against the working directory when not absolute
     * @return the verified path, or an empty result when the path leaves the repository or passes
     *         through a symbolic link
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
     * @throws FailedRunException when the path leaves the repository or passes through a symbolic
     *                            link
     */
    public SafePath required(Path candidate) {
        return this.verified(candidate)
            .orElseThrow(
                () -> new FailedRunException(
                    ("Project path safety rejected %s, which leaves the project repository "
                        + "or passes through a symbolic link").formatted(candidate)
                )
            );
    }

    private boolean freeOfSymbolicLinks(Path path) {
        return this.componentsBelowRoot(path).noneMatch(Files::isSymbolicLink);
    }

    private Stream<Path> componentsBelowRoot(Path path) {
        int rootDepth = this.root.getNameCount();
        return IntStream.range(rootDepth, path.getNameCount())
            .mapToObj(depth -> path.subpath(rootDepth, depth + 1))
            .map(this.root::resolve);
    }
}
