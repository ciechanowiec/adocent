package eu.ciechanowiec.adocent.convert;

import java.nio.file.Path;

/**
 * Where the files a conversion writes go.
 */
@FunctionalInterface
public interface OutputPlacement {

    /**
     * Gives the path of one output file.
     *
     * @param document the document being converted
     * @param filename the name of the output file
     * @return the path the file is written to
     */
    Path of(Path document, String filename);

    /**
     * Writes each file beside the document it was produced from.
     *
     * @return the placement
     */
    static OutputPlacement beside() {
        return Path::resolveSibling;
    }

    /**
     * Writes each file below one directory, in the folders the document lies in, so documents of one name
     * in different folders never replace the output of each other.
     *
     * @param directory the directory the files go to, absolute
     * @param origin    the directory the folders are counted from, which holds the document
     * @return the placement
     */
    static OutputPlacement below(Path directory, Path origin) {
        return (document, filename) -> directory.resolve(origin.relativize(document)).resolveSibling(filename)
            .normalize();
    }
}
