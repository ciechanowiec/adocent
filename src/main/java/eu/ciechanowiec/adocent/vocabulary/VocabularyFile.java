package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The project vocabulary file of one repository.
 *
 * <p>The file is initialized empty and is the author's from then on, so a repository that no longer
 * has one is a repository that adds no terms of its own rather than a broken one. A file that is
 * there and cannot be read is the opposite: it was meant to say something, and a run that carried
 * on would check the document against a vocabulary its author did not write. The two are told apart
 * by whether the file is there, because a guard asking whether it can be read answers no to both and
 * would make the second one silent.
 *
 * @param path the path of the project vocabulary file
 */
public record VocabularyFile(Path path) {

    /**
     * Reads the terms the file writes.
     *
     * @return the terms of the file, or no terms when the repository has no such file
     * @throws FailedRunException when the file is there and cannot be read, or writes a line that
     *                            is not a term
     */
    public List<VocabularyTerm> terms() {
        return Files.exists(this.path()) ? this.read() : List.of();
    }

    private List<VocabularyTerm> read() {
        try {
            return new VocabularyText(
                this.path().toString(), Files.readString(this.path())
            ).terms();
        } catch (IOException exception) {
            throw new FailedRunException(
                "The vocabulary file %s cannot be read".formatted(this.path()), exception
            );
        }
    }
}
