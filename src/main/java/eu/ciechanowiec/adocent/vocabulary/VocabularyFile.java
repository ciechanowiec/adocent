package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.host.TextFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The project vocabulary file of one repository.
 *
 * <p>The file is required even when it declares no terms. An empty file states that the project
 * adds no vocabulary, while a missing file may have lost terms the author intended to keep.
 * Reading failures remain distinct from absence, so the diagnostic names the repair each needs.
 *
 * @param path the path of the project vocabulary file
 */
public record VocabularyFile(Path path) {

    /**
     * Reads the terms the file writes.
     *
     * @return the terms of the file, or no terms when the file is empty
     * @throws FailedRunException when the file is missing, cannot be read, or writes a line that
     *                            is not a term
     */
    public List<VocabularyTerm> terms() {
        if (Files.notExists(this.path())) {
            throw new FailedRunException(
                ("The vocabulary file %s is missing. Restore it from version control "
                    + "or run 'adocent init' to create an empty file")
                    .formatted(ShownPath.here().of(this.path()))
            );
        }
        return new VocabularyText(
            this.path().toString(), new TextFile("vocabulary file", this.path()).text()
        ).terms();
    }
}
