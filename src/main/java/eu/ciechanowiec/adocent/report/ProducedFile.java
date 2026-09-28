package eu.ciechanowiec.adocent.report;

import java.util.OptionalLong;

/**
 * One file a conversion produced.
 *
 * <p>The size is what tells a reader that a format did what it was asked, since an output file of a
 * few hundred bytes is a conversion that ran and produced nothing anybody wants. A size that cannot be
 * read is left out rather than guessed at, and the file is still named, because the reader asked for
 * the file rather than for its size.
 *
 * @param name  the path of the file the conversion wrote, as the person who asked reads it
 * @param bytes how large the file is, where that could be read
 */
public record ProducedFile(String name, OptionalLong bytes) {

    private static final String NOTHING = "";

    /**
     * Writes how large the file is.
     *
     * @return the size, or nothing where it could not be read
     */
    String size() {
        return this.bytes().stream()
            .mapToObj(amount -> new Bytes(amount).written())
            .findFirst()
            .orElse(NOTHING);
    }
}
