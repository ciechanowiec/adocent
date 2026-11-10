package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Where Git keeps the data of a project repository, as the host sees it.
 *
 * <p>An ordinary clone keeps that data in the {@code .git} directory at the repository root, inside
 * the work tree. A linked worktree and a submodule keep it elsewhere and leave a {@code .git} file at
 * the root naming the place. Git then reads two directories: the Git directory of the work tree,
 * holding its {@code HEAD} and index, and the common directory, holding the objects and branches
 * every work tree of the repository shares.
 *
 * <p>The common directory is shown to a container, so what a {@code .git} file names is trusted only
 * in the two layouts Git itself writes, and both directories are named by their real paths, so
 * nothing handed on can be redirected by a symbolic link afterwards. A {@code .git} file in a
 * downloaded project could otherwise name any repository of the account, or a home directory kept
 * under version control, and have it mounted.
 *
 * <ul>
 * <li>A linked worktree has its Git directory at {@code worktrees/<name>} of a common directory
 * named {@code .git}, and the {@code gitdir} file there names the {@code .git} file of this
 * root.</li>
 * <li>A submodule has its Git directory, which is also its common one, below {@code .git/modules}
 * of a superproject holding this root, and its {@code core.worktree} names this root.</li>
 * </ul>
 *
 * <p>Neither may hold the root, because then the container would see a work tree, read-only or not,
 * beside the one it was started for.
 *
 * @param git    the Git directory of the work tree
 * @param common the common directory, which holds the Git directory
 */
public record GitDirectories(Path git, Path common) {

    private static final String MARKER = ".git";

    private static final String WORKTREES = "worktrees";

    private static final String MODULES = "modules";

    private static final String BACK_POINTER = "gitdir";

    private static final int ANSWERS = 2;

    /**
     * Finds where Git keeps the data of the repository.
     *
     * <p>An ordinary clone needs no question to Git, because its {@code .git} directory is both
     * directories at once.
     *
     * @param repository the project repository
     * @param program    the Git asked where the data of a repository kept elsewhere lies
     * @return the two directories
     * @throws FailedRunException when the {@code .git} entry is a symbolic link, when Git can't name the
     *                            directories, or when they don't form a layout Git writes for this root
     */
    public static GitDirectories of(ProjectRepository repository, GitProgram program) {
        Path root = repository.root();
        Path marker = root.resolve(MARKER);
        if (Files.isSymbolicLink(marker)) {
            throw new FailedRunException(
                "The .git entry of %s is a symbolic link, which adocent doesn't follow".formatted(root)
            );
        }
        return Files.isDirectory(marker, LinkOption.NOFOLLOW_LINKS) ? inRoot(root) : asked(root, program);
    }

    /**
     * Gives the directories of a repository keeping its Git data in the {@code .git} directory of its
     * root, which is both directories at once.
     *
     * @param root the project repository root
     * @return the two directories
     */
    public static GitDirectories inRoot(Path root) {
        Path marker = root.resolve(MARKER);
        return new GitDirectories(marker, marker);
    }

    /**
     * Tells whether the data lies outside the {@code .git} directory of the repository root.
     *
     * @param root the project repository root
     * @return whether a container seeing only the root would see no Git data at all
     */
    public boolean apartFrom(Path root) {
        return !this.git().equals(root.resolve(MARKER));
    }

    /**
     * Names the Git directory relative to the common one.
     *
     * @return the path from the common directory down to the Git directory, empty when they are one
     */
    public Path withinCommon() {
        return this.common().relativize(this.git());
    }

    /*
     * Git names the common directory relative to the directory it was started in when it can, which
     * is the root here.
     */
    private static GitDirectories asked(Path root, GitProgram program) {
        List<String> answers = program.required(
            root, "Git could not tell where it keeps the data of %s".formatted(root),
            List.of("rev-parse", "--absolute-git-dir", "--git-common-dir")
        ).output().lines().toList();
        if (answers.size() != ANSWERS) {
            throw new FailedRunException("Git did not tell where it keeps the data of %s".formatted(root));
        }
        GitDirectories directories = new GitDirectories(
            real(Path.of(answers.getFirst())), real(root.resolve(answers.getLast()))
        );
        directories.verifiedFor(real(root), program);
        return directories;
    }

    private void verifiedFor(Path root, GitProgram program) {
        Optional<String> flaw = this.flaw(root, program);
        if (flaw.isPresent()) {
            throw this.refused(root, flaw.get());
        }
    }

    /*
     * Names where the Git data lies when that place disqualifies it, and nothing when Git wrote it there
     * for this root.
     */
    private Optional<String> flaw(Path root, GitProgram program) {
        if (!this.git().startsWith(this.common())) {
            return Optional.of("outside its common directory");
        }
        return this.misplaced(root, program);
    }

    private Optional<String> misplaced(Path root, GitProgram program) {
        if (root.startsWith(this.common()) || root.startsWith(this.git())) {
            return Optional.of("in a directory holding the repository itself");
        }
        return this.linkedTo(root, program) ? Optional.empty()
            : Optional.of("in no layout that Git writes for a linked worktree or a submodule of it");
    }

    private boolean linkedTo(Path root, GitProgram program) {
        return this.git().equals(this.common()) ? this.submoduleOf(root, program) : this.worktreeOf(root);
    }

    /*
     * Git writes a linked worktree's directory at worktrees/<name> of the common directory, and writes
     * there the path of the .git file it left in the work tree, absolute or relative to that directory.
     */
    private boolean worktreeOf(Path root) {
        Path expected = root.resolve(MARKER);
        return MARKER.equals(named(this.common()))
            && this.common().resolve(WORKTREES).equals(this.git().getParent())
            && readable(this.git().resolve(BACK_POINTER))
                .map(pointer -> this.git().resolve(pointer.strip()).normalize())
                .flatMap(GitDirectories::realIfPresent)
                .filter(expected::equals)
                .isPresent();
    }

    /*
     * Git writes a submodule's directory below .git/modules of the superproject, and records the work
     * tree it belongs to as core.worktree, relative to that directory.
     */
    private boolean submoduleOf(Path root, GitProgram program) {
        Optional<Path> superproject = superprojectOf(this.git());
        GitReply worktree = program.answer(
            this.git(), List.of("config", "--file", this.git().resolve("config").toString(), "--get", "core.worktree")
        );
        return superproject.filter(root::startsWith).isPresent() && worktree.code() == 0
            && realIfPresent(this.git().resolve(worktree.output().strip()).normalize()).filter(root::equals)
                .isPresent();
    }

    /*
     * The superproject is the directory holding the .git directory whose modules directory the Git
     * directory lies below.
     */
    private static Optional<Path> superprojectOf(Path git) {
        return IntStream.range(1, git.getNameCount() - 1)
            .filter(index -> MARKER.equals(git.getName(index).toString()))
            .filter(index -> MODULES.equals(git.getName(index + 1).toString()))
            .mapToObj(index -> git.getRoot().resolve(git.subpath(0, index)))
            .findFirst();
    }

    private FailedRunException refused(Path root, String where) {
        return new FailedRunException(
            "The .git file of %s names Git data at %s %s, so adocent won't show it to the container".formatted(
                root, this.git(), where
            )
        );
    }

    private static String named(Path directory) {
        return Optional.ofNullable(directory.getFileName()).map(Path::toString).orElse("");
    }

    private static Optional<String> readable(Path file) {
        try {
            return Optional.of(Files.readString(file));
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private static Optional<Path> realIfPresent(Path path) {
        try {
            return Optional.of(path.toRealPath());
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private static Path real(Path directory) {
        try {
            return directory.toRealPath();
        } catch (IOException exception) {
            throw new FailedRunException(
                "The Git directory %s can't be read: %s".formatted(directory, exception.getMessage()), exception
            );
        }
    }
}
