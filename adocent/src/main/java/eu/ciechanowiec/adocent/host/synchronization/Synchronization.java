package eu.ciechanowiec.adocent.host.synchronization;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * What one run of the initialization command did to the project.
 *
 * <p>A file is told as created when the run wrote it where nothing stood, as updated when the run
 * replaced bytes that differed from what adocent defines or added to them, and as unchanged otherwise.
 * An excluded guideline that existed is reported as removed. An initialized file already in place
 * is unchanged by definition, because it belongs to the author
 * from its creation on and the run never writes it again.
 *
 * <p>A run that created the Git repository tells the initial commit it made and the tree of files that
 * commit left behind. A run that set a project up inside another one names the project around it.
 *
 * @param root      the project root
 * @param files     every project file the run synchronized, in the order the run wrote them
 * @param enclosing the root of the project the run set this one up inside, when there is one
 * @param commit    the initial commit the run made, when it created the repository
 * @param tree      the entries of the file tree after the initial commit, empty when none was made
 */
public record Synchronization(
    Path root, List<File> files, Optional<Path> enclosing, Optional<Commit> commit, List<TreeEntry> tree
) {

    /**
     * Copies the files and the tree so that the result states what it was given.
     */
    public Synchronization {
        files = List.copyOf(files);
        tree = List.copyOf(tree);
    }

    @Override
    public List<File> files() {
        return List.copyOf(this.files);
    }

    @Override
    public List<TreeEntry> tree() {
        return List.copyOf(this.tree);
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
         * The run replaced a file whose bytes differed from what adocent defines, or added to it.
         */
        UPDATED,

        /**
         * The run removed a guideline excluded by the project configuration.
         */
        REMOVED,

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

    /**
     * The initial commit a run made.
     *
     * @param abbreviated the abbreviated name Git gives the commit
     * @param subject     the subject of the commit message
     */
    public record Commit(String abbreviated, String subject) {
    }
}
