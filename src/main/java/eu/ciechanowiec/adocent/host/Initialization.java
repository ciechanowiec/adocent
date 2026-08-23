package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
        verifiedTargets(repository, layout);
        created(directories);
        int replaced = replaced(repository, layout);
        int retained = retained(repository, layout);
        return "Replaced %d controlled files, created or retained %d initialized files"
            .formatted(replaced, retained);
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

    private static void verifiedTargets(ProjectRepository repository, ProjectLayout layout) {
        targets(repository, layout).forEach(Initialization::refuseIrregularFile);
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

    private static List<Path> targets(ProjectRepository repository, ProjectLayout layout) {
        return Stream.concat(
            layout.controlledFiles().stream(), layout.initializedFiles().stream()
        )
            .map(relative -> repository.required(repository.root().resolve(relative)).value())
            .toList();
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

    private static int replaced(ProjectRepository repository, ProjectLayout layout) {
        layout.controlledFiles().forEach(
            relative -> new InitializationResource(relative)
                .copiedTo(repository.root().resolve(relative))
        );
        return layout.controlledFiles().size();
    }

    private static int retained(ProjectRepository repository, ProjectLayout layout) {
        layout.initializedFiles().stream()
            .filter(relative -> !Files.exists(repository.root().resolve(relative)))
            .forEach(
                relative -> new InitializationResource(relative)
                    .copiedTo(repository.root().resolve(relative))
            );
        return layout.initializedFiles().size();
    }
}
