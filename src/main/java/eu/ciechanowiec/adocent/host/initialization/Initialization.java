package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ignore.IgnoredPaths;
import eu.ciechanowiec.adocent.host.synchronization.FileTree;
import eu.ciechanowiec.adocent.host.synchronization.OriginalFile;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import eu.ciechanowiec.adocent.host.synchronization.SynchronizationBackup;
import eu.ciechanowiec.adocent.host.synchronization.TreeEntry;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * One run of the initialization command.
 *
 * <p>The run sets a project up where there is none and keeps one in order where there is. A working
 * directory that belongs to no Git repository becomes the root of a new one, and a repository with no
 * commit yet receives its initial commit once its files are in place.
 *
 * <p>The run validates every path it will touch, and settles that Git can commit and that the ignore
 * guarantee can be met, before it writes anything at all. That ordering is the atomicity of the command
 * as a whole: a target that adocent refuses stops the run while every existing file still holds the
 * bytes it held before, so a refusal leaves nothing half applied. Each individual write is atomic in
 * turn, because a file is replaced by one move. Creating the repository is the first write, because the
 * ignore guarantee is read from Git and Git reads it from a repository.
 *
 * <p>The original files are retained until synchronization completes. A failed write, removal, or
 * ignore verification restores those originals and removes newly written files. Git creation and
 * committing sit outside that transaction. A commit that failed is retried by the next run, because
 * the next run finds the branch still without one.
 *
 * <p>A foreign file is never read, written, or deleted. Only the paths the layout names are touched,
 * apart from what the initial commit records.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 * @param account          the account the run works for
 */
public record Initialization(Path workingDirectory, HostAccount account) {

    /**
     * Sets the project repository up where it is missing and synchronizes its project files.
     *
     * @return what the run did to the repository and to each project file
     * @throws FailedRunException when the run would create a repository in the home directory or the
     *                            filesystem root, when Git is missing or cannot commit, when a path
     *                            fails project path safety, when a target path holds something other
     *                            than a regular file, or when the ignore guarantee cannot be met
     */
    public Synchronization performed() {
        Optional<ProjectRepository> found = ProjectRepository.discoveredFrom(this.workingDirectory());
        ProjectRepository repository = found.orElseGet(this::prospective);
        GitProgram git = this.account().git();
        git.verifiedAvailable(repository.root());
        InitialCommit initial = new InitialCommit(repository, git);
        boolean creating = found.isEmpty();
        boolean committing = creating || initial.awaited();
        if (committing) {
            initial.identityVerified(repository.root());
        }
        Targets targets = Targets.verified(repository, creating);
        if (creating) {
            git.required(repository.root(), "Creating the Git repository failed", List.of("init", "--quiet"));
        }
        List<Synchronization.File> files = targets.applied(new IgnoredPaths(repository, git));
        Optional<Synchronization.Commit> commit = Optional.of(initial).filter(_ -> committing).map(InitialCommit::made);
        List<TreeEntry> tree = commit.map(_ -> new FileTree(repository, git).entries()).orElseGet(List::of);
        return new Synchronization(repository.root(), files, creating, commit, tree);
    }

    /*
     * The repository a run creates is rooted where the run stands. The home directory and the
     * filesystem root hold far more than one project, and a repository there would take every file
     * below it into the initial commit, so neither becomes one.
     */
    private ProjectRepository prospective() {
        Path root = this.workingDirectory().toAbsolutePath().normalize();
        if (Optional.ofNullable(root.getParent()).isEmpty()) {
            throw refused(root, "the file system root");
        }
        if (root.equals(this.account().home().toAbsolutePath().normalize())) {
            throw refused(root, "the home directory");
        }
        return new ProjectRepository(root);
    }

    private static FailedRunException refused(Path root, String place) {
        return new FailedRunException(
            ("%s belongs to no Git repository, and adocent init creates none in %s. "
                + "Run 'adocent init' in the directory of the project").formatted(root, place)
        );
    }

    /*
     * Every path the run writes, verified before the first write. The ignore guarantee is settled
     * against Git before anything is written as well, because a probe Git cannot be brought to
     * ignore from the root file would otherwise be found only after the other files were written.
     */
    private record Targets(
        ProjectRepository repository, List<Path> directories, List<Target> controlled,
        List<Target> initialized, List<Target> templates, List<Target> forbidden, Target ignoreFile
    ) {

        Targets {
            directories = List.copyOf(directories);
            controlled = List.copyOf(controlled);
            initialized = List.copyOf(initialized);
            templates = List.copyOf(templates);
            forbidden = List.copyOf(forbidden);
        }

        static Targets verified(ProjectRepository repository, boolean creating) {
            ProjectLayout layout = new ProjectLayout(WritingGuidelines.in(repository));
            return new Targets(
                repository,
                verifiedDirectories(repository, layout),
                verifiedTargets(repository, layout.controlledFiles()),
                verifiedTargets(repository, layout.initializedFiles()),
                creating ? verifiedTargets(repository, layout.templateFiles()) : List.of(),
                verifiedTargets(repository, layout.forbiddenGuidelines()),
                verifiedTargets(repository, layout.guardedFiles()).getFirst()
            );
        }

        List<Synchronization.File> applied(IgnoredPaths ignored) {
            ignored.attainable();
            List<OriginalFile> originals = Stream.of(
                this.controlled(), this.initialized(), this.templates(), this.forbidden(), List.of(this.ignoreFile())
            ).flatMap(List::stream).map(target -> new OriginalFile(target.file())).toList();
            return new SynchronizationBackup(this.repository(), originals).applied(
                () -> this.synchronizedFiles(ignored)
            );
        }

        private List<Synchronization.File> synchronizedFiles(IgnoredPaths ignored) {
            created(this.directories());
            List<Synchronization.File> files = Stream.of(
                this.controlled().stream().map(Target::replacing),
                this.initialized().stream().map(Target::retaining),
                this.templates().stream().map(Target::retaining),
                this.forbidden().stream().filter(target -> Files.exists(target.file().value())).map(Target::removal)
            ).flatMap(stream -> stream).toList();
            this.written();
            return Stream.concat(files.stream(), Stream.of(this.ignoring(ignored))).toList();
        }

        private void written() {
            this.controlled().forEach(target -> target.written(this.repository()));
            Stream.concat(this.initialized().stream(), this.templates().stream())
                .filter(target -> !Files.exists(target.file().value()))
                .forEach(target -> target.written(this.repository()));
            this.forbidden().forEach(target -> OriginalFile.removed(target.file()));
        }

        private Synchronization.File ignoring(IgnoredPaths ignored) {
            Synchronization.Change change = ignored.ensured(this.ignoreFile().file());
            ignored.verified();
            return new Synchronization.File(this.ignoreFile().file().value(), change);
        }

        private static List<Path> verifiedDirectories(
            ProjectRepository repository, ProjectLayout layout
        ) {
            return layout.directories().stream()
                .map(relative -> repository.required(repository.root().resolve(relative)).value())
                .peek(Targets::refuseNonDirectory)
                .toList();
        }

        private static void refuseNonDirectory(Path directory) {
            boolean occupied = Files.exists(directory) && !Files.isDirectory(directory);
            if (occupied) {
                throw new FailedRunException(
                    "%s has to be a directory, but another file type occupies the path"
                        .formatted(directory)
                );
            }
        }

        private static List<Target> verifiedTargets(
            ProjectRepository repository, Collection<String> relatives
        ) {
            return relatives.stream()
                .map(
                    relative -> new Target(
                        relative, repository.required(repository.root().resolve(relative))
                    )
                ).peek(target -> refuseIrregularFile(target.file().value()))
                .toList();
        }

        private static void refuseIrregularFile(Path target) {
            boolean occupied = Files.exists(target) && !Files.isRegularFile(target);
            if (occupied) {
                throw new FailedRunException(
                    "%s has to be a regular file, but a directory or a special file occupies the path"
                        .formatted(target)
                );
            }
        }

        private static void created(Iterable<Path> directories) {
            directories.forEach(Targets::createdDirectory);
        }

        private static void createdDirectory(Path directory) {
            try {
                Files.createDirectories(directory);
            } catch (IOException exception) {
                throw new UncheckedIOException(
                    "Creating %s failed".formatted(directory), exception
                );
            }
        }

    }

    /*
     * One file the run writes: the resource that supplies it and the verified path it goes to. The
     * two travel together from the validation that produced the path to the write that uses it,
     * because a path verified and then thrown away leaves the write resolving a raw path again and
     * the verification standing for nothing.
     *
     * What a write will do is read before any write is applied, because afterwards every file holds
     * what adocent defines and the difference the run made can no longer be seen.
     */
    private record Target(String resource, SafePath file) {

        Synchronization.File replacing() {
            Path path = this.file().value();
            boolean current = new InitializationResource(this.resource()).matches(path);
            return this.changed(current ? Synchronization.Change.UNCHANGED : Synchronization.Change.UPDATED);
        }

        Synchronization.File retaining() {
            return this.changed(Synchronization.Change.UNCHANGED);
        }

        Synchronization.File removal() {
            return new Synchronization.File(this.file().value(), Synchronization.Change.REMOVED);
        }

        void written(ProjectRepository repository) {
            new InitializationResource(this.resource()).copiedTo(repository, this.file());
        }

        private Synchronization.File changed(Synchronization.Change existing) {
            Path path = this.file().value();
            return new Synchronization.File(
                path, Files.exists(path) ? existing : Synchronization.Change.CREATED
            );
        }
    }
}
