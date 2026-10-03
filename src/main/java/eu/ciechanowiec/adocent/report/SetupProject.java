package eu.ciechanowiec.adocent.report;

/**
 * The project an initialization set up, as its report names it.
 *
 * @param name              the name of the project directory
 * @param repositoryCreated whether the run created the Git repository rather than finding one
 * @param commit            the abbreviated name of the initial commit the run made
 * @param readme            the path of {@code README.adoc}, as the person who asked reads it
 * @param readmeCreated     whether the run wrote {@code README.adoc} from the template
 */
public record SetupProject(
    String name, boolean repositoryCreated, String commit, String readme, boolean readmeCreated
) {
}
