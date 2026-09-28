package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.TextFile;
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
     * @throws FailedRunException when the file is missing, may not be read, or is not UTF-8 text
     */
    List<String> lines() {
        return new TextFile("file", this.file()).lines();
    }
}
