package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.InitCommand;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.guarded.GuardedFile;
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
 * <p>The run works on the directory it starts from and on no other. It sets a project up there when the
 * directory holds none and keeps the project in order when it does, whether the directory is the top of
 * a Git repository or lies below it. A directory that belongs to no Git repository becomes the top of a
 * new one, which receives its initial commit once its files are in place. A repository that was already
 * there is never committed to, because it may hold work that has nothing to do with the project.
 *
 * <p>The run validates every path it will touch, and settles that Git can commit and that the guarded
 * files can have their effect, before it writes anything at all. That ordering is the atomicity of the command
 * as a whole: a target that adocent refuses stops the run while every existing file still holds the
 * bytes it held before, so a refusal leaves nothing half applied. Each file is replaced
 * by one move, so none is ever half written. A directory that gives way to a link is deleted just before
 * the link is moved into its place. Creating the repository is the first write, because the
 * effect of some guarded files is read from Git and Git reads it from a repository.
 *
 * <p>The original files are retained until synchronization completes. A failed write, removal, or
 * verification of a guarded file restores those originals and removes newly written files. A
 * directory that gave way to a link is not restored. Git creation and
 * committing sit outside that transaction. A commit that failed leaves its files staged for the person
 * to commit.
 *
 * <p>A foreign file is never read, written, or deleted. Only the paths the layout names are touched,
 * apart from what the initial commit records.
 *
 * @param workingDirectory the directory the run sets up or synchronizes
 * @param account          the account the run works for
 */
public record Initialization(Path workingDirectory, HostAccount account) {

    /**
     * Sets the project up where it is missing and synchronizes its project files.
     *
     * @return what the run did to the repository and to each project file
     * @throws FailedRunException when the run would create a repository in the home directory or the
     *                            filesystem root, when the directory belongs to the files Git or a
     *                            project keeps, when Git is missing or cannot commit, when a path
     *                            fails project path safety, when a target path holds something other
     *                            than a regular file, when anything but a link or a directory holding
     *                            only {@code SKILL.md} occupies the path of a link, or when a guarded
     *                            file cannot have its effect
     */
    public Synchronization performed() {
        ProjectRepository repository = new ProjectRepository(this.workingDirectory().toAbsolutePath().normalize());
        boolean creating = ProjectRepository.discoveredFrom(repository.root()).isEmpty();
        this.settled(repository, creating);
        GitProgram git = this.account().git();
        git.verifiedAvailable(repository.root());
        InitialCommit initial = new InitialCommit(repository, git);
        if (creating) {
            initial.identityVerified(repository.root());
        }
        boolean starting = Files.notExists(repository.root().resolve(ConfigurationFile.PATH));
        Targets targets = Targets.verified(repository, starting);
        if (creating) {
            git.required(repository.root(), "Creating the Git repository failed", List.of("init", "--quiet"));
        }
        List<Synchronization.File> files = targets.applied(new GuardedFiles(repository, git).all());
        Optional<Synchronization.Commit> commit = Optional.of(initial).filter(_ -> creating).map(InitialCommit::made);
        List<TreeEntry> tree = commit.map(_ -> new FileTree(repository, git).entries()).orElseGet(List::of);
        Optional<Path> enclosing = repository.enclosing().filter(_ -> starting).map(ProjectRepository::root);
        return new Synchronization(repository.root(), files, enclosing, commit, tree);
    }

    private void settled(ProjectRepository repository, boolean creating) {
        if (creating) {
            this.creatable(repository.root());
        }
        if (repository.insideReservedDirectory()) {
            throw new FailedRunException(
                ("%s lies among the files Git or an adocent project keeps for itself. "
                    + "Run %s in the directory of the project").formatted(repository.root(), InitCommand.quoted())
            );
        }
    }

    /*
     * The repository a run creates is rooted where the run stands. The home directory and the
     * filesystem root hold far more than one project, and a repository there would take every file
     * below it into the initial commit, so neither becomes one.
     */
    private void creatable(Path root) {
        if (Optional.ofNullable(root.getParent()).isEmpty()) {
            throw refused(root, "the file system root");
        }
        if (root.equals(this.account().home().toAbsolutePath().normalize())) {
            throw refused(root, "the home directory");
        }
    }

    private static FailedRunException refused(Path root, String place) {
        return new FailedRunException(
            ("%s belongs to no Git repository, and adocent creates none in %s. "
                + "Run %s in the directory of the project").formatted(root, place, InitCommand.quoted())
        );
    }

    /*
     * Every path the run writes, verified before the first write. The links are checked at the same
     * point but not held here, because the layout gives them again unchanged. The guarded files are
     * settled before anything is written as well, because an effect the run cannot bring about would
     * otherwise be found only after the other files were written.
     */
    private record Targets(
        ProjectRepository repository, List<Path> directories, List<Target> controlled,
        List<Target> initialized, List<Target> templates, List<Target> forbidden, List<Target> guarded
    ) {

        Targets {
            directories = List.copyOf(directories);
            controlled = List.copyOf(controlled);
            initialized = List.copyOf(initialized);
            templates = List.copyOf(templates);
            forbidden = List.copyOf(forbidden);
            guarded = List.copyOf(guarded);
        }

        /*
         * A template starts a project off and belongs to the author afterwards, so a run that finds the
         * project set up already does not bring back a document the author removed.
         */
        static Targets verified(ProjectRepository repository, boolean starting) {
            ProjectLayout layout = new ProjectLayout(WritingGuidelines.in(repository));
            List<Path> directories = verifiedDirectories(repository, layout);
            ProjectLayout.links(repository).forEach(ControlledLink::replaceable);
            return new Targets(
                repository,
                directories,
                verifiedTargets(repository, layout.controlledFiles()),
                verifiedTargets(repository, layout.initializedFiles()),
                starting ? verifiedTargets(repository, layout.templateFiles()) : List.of(),
                verifiedTargets(repository, layout.forbiddenGuidelines()),
                verifiedTargets(repository, layout.guardedFiles())
            );
        }

        List<Synchronization.File> applied(List<GuardedFile> guards) {
            guards.forEach(GuardedFile::attainable);
            List<OriginalFile> originals = Stream.of(
                this.controlled(), this.initialized(), this.templates(), this.forbidden(), this.guarded()
            ).flatMap(List::stream).map(target -> new OriginalFile(target.file())).toList();
            return new SynchronizationBackup(this.repository(), originals).applied(
                () -> this.synchronizedFiles(guards)
            );
        }

        /*
         * The links come last, because the backup restores files alone. A file system that refuses links
         * fails the run before anything at the path is removed. A failure after that loses at most a
         * directory holding only SKILL.md, and the next run writes the link.
         */
        private List<Synchronization.File> synchronizedFiles(List<GuardedFile> guards) {
            created(this.directories());
            List<Synchronization.File> files = Stream.of(
                this.controlled().stream().map(Target::replacing),
                this.initialized().stream().map(Target::retaining),
                this.templates().stream().map(Target::retaining),
                this.forbidden().stream().filter(target -> Files.exists(target.file().value())).map(Target::removal)
            ).flatMap(stream -> stream).toList();
            List<ControlledLink> links = ProjectLayout.links(this.repository());
            List<Synchronization.File> linked = links.stream().map(ControlledLink::planned).toList();
            this.written();
            List<Synchronization.File> supplemented = guards.stream().map(this::guarding).toList();
            links.forEach(ControlledLink::written);
            return Stream.of(files, linked, supplemented).flatMap(List::stream).toList();
        }

        private void written() {
            this.controlled().forEach(target -> target.written(this.repository()));
            Stream.concat(this.initialized().stream(), this.templates().stream())
                .filter(target -> !Files.exists(target.file().value()))
                .forEach(target -> target.written(this.repository()));
            this.forbidden().forEach(target -> OriginalFile.removed(target.file()));
        }

        private Synchronization.File guarding(GuardedFile guard) {
            SafePath file = this.guarded().stream().filter(target -> target.resource().equals(guard.path()))
                .map(Target::file).findFirst().orElseThrow();
            return new Synchronization.File(file.value(), guard.ensured(file));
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
                    "%s has to be a directory, but another file type occupies the path".formatted(directory)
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
                    "%s has to be a regular file, but a directory or a special file occupies the path".formatted(target)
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
