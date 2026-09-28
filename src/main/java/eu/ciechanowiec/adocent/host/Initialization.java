package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

/**
 * One run of the initialization command.
 *
 * <p>The run validates every path it will touch before it writes anything at all. That ordering is
 * the atomicity of the command as a whole: a target that adocent refuses stops the run while every
 * existing file still holds the bytes it held before, so a refusal leaves nothing half applied. Each
 * individual write is atomic in turn, because a controlled file is replaced by one move.
 *
 * <p>What that ordering does not give is an undoing. Once the first write is applied, a failure of a
 * later one leaves the earlier writes standing, and the run keeps no copy of what they replaced. The
 * command is idempotent, so the way back from a half-applied run is to run it again rather than to
 * unwind it, and buffering the prior bytes of every controlled file to unwind a failure that a later
 * run repairs anyway would buy nothing.
 *
 * <p>A foreign file is never read, written, or deleted. Only the paths the layout names are touched.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 */
public record Initialization(Path workingDirectory) {

    /**
     * Synchronizes the project files with the states the layout defines.
     *
     * @return what the run did to each project file
     * @throws FailedRunException when the run is outside a Git repository, when a path fails project
     *                            path safety, or when a target path holds something other than a regular file
     */
    public Synchronization performed() {
        ProjectRepository repository = ProjectRepository.requiredAt(this.workingDirectory());
        ProjectLayout layout = new ProjectLayout();
        List<Path> directories = verifiedDirectories(repository, layout);
        List<Target> controlled = verifiedTargets(repository, layout.controlledFiles());
        List<Target> initialized = verifiedTargets(repository, layout.initializedFiles());
        created(directories);
        List<Synchronization.File> files = Stream.concat(
            controlled.stream().map(Target::replacing),
            initialized.stream().map(Target::retaining)
        ).toList();
        replaced(repository, controlled);
        retained(repository, initialized);
        return new Synchronization(files);
    }

    private static List<Path> verifiedDirectories(
        ProjectRepository repository, ProjectLayout layout
    ) {
        return layout.directories().stream()
            .map(relative -> repository.required(repository.root().resolve(relative)).value())
            .peek(Initialization::refuseNonDirectory)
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
            )
            .peek(target -> refuseIrregularFile(target.file().value()))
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
        directories.forEach(Initialization::createdDirectory);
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

    private static void replaced(ProjectRepository repository, Collection<Target> controlled) {
        controlled.forEach(target -> written(repository, target));
    }

    private static void retained(ProjectRepository repository, Collection<Target> initialized) {
        initialized.stream()
            .filter(target -> !Files.exists(target.file().value()))
            .forEach(target -> written(repository, target));
    }

    private static void written(ProjectRepository repository, Target target) {
        new InitializationResource(target.resource()).copiedTo(repository, target.file());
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

        private Synchronization.File changed(Synchronization.Change existing) {
            Path path = this.file().value();
            return new Synchronization.File(
                path, Files.exists(path) ? existing : Synchronization.Change.CREATED
            );
        }
    }
}
