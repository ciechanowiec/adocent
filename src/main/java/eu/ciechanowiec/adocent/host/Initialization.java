package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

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
     * @return the report naming how many files were replaced and how many were created or retained
     * @throws FailedRunException when the run is outside a Git repository, when a path fails project
     *                            path safety, or when a target path holds something other than a regular file
     */
    public String performed() {
        ProjectRepository repository = ProjectRepository.requiredAt(this.workingDirectory());
        ProjectLayout layout = new ProjectLayout();
        List<Path> directories = verifiedDirectories(repository, layout);
        List<Target> controlled = verifiedTargets(repository, layout.controlledFiles());
        List<Target> initialized = verifiedTargets(repository, layout.initializedFiles());
        created(directories);
        replaced(repository, controlled);
        retained(repository, initialized);
        return "Replaced %d controlled files, created or retained %d initialized files"
            .formatted(controlled.size(), initialized.size());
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
     */
    private record Target(String resource, SafePath file) {
    }
}
