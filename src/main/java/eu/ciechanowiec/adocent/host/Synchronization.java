package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;
import java.util.List;

/**
 * What one run of the initialization command did to each project file.
 *
 * <p>A file is told as created when the run wrote it where nothing stood, as updated when the run
 * replaced bytes that differed from what adocent defines, and as unchanged otherwise. An initialized
 * file already in place is unchanged by definition, because it belongs to the author from its
 * creation on and the run never writes it again.
 *
 * @param files every project file the run synchronized, in the order the layout names them
 */
public record Synchronization(List<File> files) {

    /**
     * Copies the files so that the result states the files it was given.
     */
    public Synchronization {
        files = List.copyOf(files);
    }

    @Override
    public List<File> files() {
        return List.copyOf(this.files);
    }

    /**
     * What happened to one project file.
     */
    public enum Change {

        /**
         * The run wrote the file where nothing stood.
         */
        CREATED,

        /**
         * The run replaced a file whose bytes differed from what adocent defines.
         */
        UPDATED,

        /**
         * The file already held what the run would write, or belongs to the author.
         */
        UNCHANGED
    }

    /**
     * One synchronized project file.
     *
     * @param path   the absolute path of the file
     * @param change what the run did to it
     */
    public record File(Path path, Change change) {
    }
}
