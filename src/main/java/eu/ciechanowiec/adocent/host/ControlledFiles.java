package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;

/**
 * The preflight that every lint run passes before it reads a document.
 *
 * <p>A controlled file whose bytes drifted from the initialization resource would let a project
 * quietly run against a guideline or a schema that adocent did not write, so the drift stops the run
 * instead of being tolerated.
 *
 * <p>Creating a rule passes the same preflight, for the other thing it settles. A repository holding
 * every controlled file as adocent wrote it is an initialized one, and a rule is written into the
 * directory the layout puts it in, which an uninitialized repository does not have.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 */
public record ControlledFiles(Path workingDirectory) {

    /**
     * Compares every controlled file with the initialization resource that supplies it.
     *
     * @throws FailedRunException when a controlled file is missing or holds different bytes
     */
    public void verified() {
        ProjectRepository repository = ProjectRepository.requiredAt(this.workingDirectory());
        new ProjectLayout().controlledFiles().forEach(
            relative -> compared(repository, relative)
        );
    }

    private static void compared(ProjectRepository repository, String relative) {
        Path target = repository.required(repository.root().resolve(relative)).value();
        if (!new InitializationResource(relative).matches(target)) {
            throw new FailedRunException(
                "The controlled file %s is missing or was changed. Run 'adocent init'".formatted(
                    relative
                )
            );
        }
    }
}
