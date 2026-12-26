package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The preflight that every lint run passes before it reads a document.
 *
 * <p>A controlled file whose bytes drifted from the initialization resource would let a project
 * quietly run against a guideline that adocent did not write, so the drift stops the run
 * instead of being tolerated. The links the layout names are held to their targets for the same reason.
 *
 * <p>The command and preview share this check. Both require the catalog's project structure before
 * comparing controlled contents, while initialized files keep the author's edits.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 */
public record ControlledFiles(Path workingDirectory) {

    /**
     * Verifies the project structure and compares controlled files with their initialization resources.
     *
     * @throws FailedRunException when the project structure is invalid, a controlled file is
     *                            missing or holds different bytes, or a link of the layout is missing
     *                            or leads elsewhere
     */
    public void verified() {
        ProjectRepository repository = ProjectRepository.requiredAt(this.workingDirectory());
        new ProjectStructure(repository).verified();
        ProjectLayout layout = new ProjectLayout(WritingGuidelines.in(repository));
        layout.forbiddenGuidelines().forEach(relative -> forbidden(repository, relative));
        layout.controlledFiles().forEach(
            relative -> compared(repository, relative)
        );
        ProjectLayout.links(repository).forEach(ControlledLink::verified);
    }

    private static void forbidden(ProjectRepository repository, String relative) {
        Path target = repository.required(repository.root().resolve(relative)).value();
        if (Files.exists(target)) {
            throw new FailedRunException(
                "The configuration setting guidelines forbids %s. %s to remove it".formatted(
                    relative, repository.remedy()
                )
            );
        }
    }

    private static void compared(ProjectRepository repository, String relative) {
        Path target = repository.required(repository.root().resolve(relative)).value();
        if (!new InitializationResource(relative).matches(target)) {
            throw new FailedRunException(
                "The controlled file %s is missing or was changed. %s".formatted(
                    relative, repository.remedy()
                )
            );
        }
    }
}
