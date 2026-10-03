package eu.ciechanowiec.adocent.report;

import java.nio.file.Path;
import java.util.Optional;

/**
 * The project an initialization set up, as its report names it.
 *
 * @param directory         the project directory, absolute and normalized
 * @param repositoryCreated whether the run created the Git repository rather than finding one
 * @param commit            the abbreviated name of the initial commit the run made
 * @param readme            the path of {@code README.adoc}, as the person who asked reads it
 * @param readmeCreated     whether the run wrote {@code README.adoc} from the template
 */
public record SetupProject(
    Path directory, boolean repositoryCreated, String commit, String readme, boolean readmeCreated
) {

    /**
     * Gives the name the project directory goes by.
     *
     * @return the last element of the directory path, or the whole path where it has none
     */
    public String name() {
        return Optional.ofNullable(this.directory().getFileName()).map(Path::toString).orElse(
            this.directory().toString()
        );
    }
}
