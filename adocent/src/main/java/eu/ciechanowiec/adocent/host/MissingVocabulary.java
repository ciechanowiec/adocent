package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;

/**
 * The recovery advice shared by layout validation and direct vocabulary reading.
 *
 * @param path the missing file whose previous terms may need to be restored
 */
public record MissingVocabulary(Path path) {

    /**
     * Names restoration before the alternative of creating an empty vocabulary.
     *
     * @return the failure reported at either vocabulary boundary
     */
    public FailedRunException failure() {
        return new FailedRunException(
            "The vocabulary file %s is missing. Restore it from version control. %s to create an empty file instead"
                .formatted(ShownPath.here().of(this.path()), ProjectRepository.requiredAt(this.path()).remedy())
        );
    }
}
