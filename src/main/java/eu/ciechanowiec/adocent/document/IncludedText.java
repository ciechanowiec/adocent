package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The text of one file an expansion reads, the input or a file it includes.
 *
 * @param file the file to read
 */
record IncludedText(Path file) {

    /**
     * Reads every line of the file as UTF-8 text.
     *
     * @return the lines, in the order they were written
     * @throws FailedRunException when the file cannot be read as UTF-8 text
     */
    List<String> lines() {
        try {
            return Files.readAllLines(this.file());
        } catch (IOException exception) {
            throw new FailedRunException(
                "The file %s cannot be read as UTF-8 text".formatted(this.file()), exception
            );
        }
    }
}
