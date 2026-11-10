package eu.ciechanowiec.adocent.preview;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The states of a set of files of one project repository, read at one moment.
 *
 * <p>The files are named relative to the project repository root, because the host and the copy of
 * adocent inside the runtime image see that root at different places and agree on nothing else. Two
 * readings are the same reading when they name the same files with the same states.
 *
 * @param states the state of each file, by its path relative to the project repository root
 */
public record FileDigests(SortedMap<String, String> states) {

    /**
     * Copies the states so that the reading states what it was given, in the order of the paths.
     */
    public FileDigests {
        states = sorted(states);
    }

    /**
     * Reads the given files under a root.
     *
     * @param root  the project repository root
     * @param paths the files to read, relative to the root
     * @return the state of each file
     */
    public static FileDigests read(Path root, Collection<String> paths) {
        return new FileDigests(
            paths.stream().distinct().collect(
                Collectors.toMap(
                    Function.identity(),
                    path -> new FileDigest(root.resolve(path)).value(),
                    (first, _) -> first,
                    TreeMap::new
                )
            )
        );
    }

    /**
     * Creates a reading from states already read.
     *
     * @param states the state of each file, by its path relative to the project repository root
     * @return the reading
     */
    public static FileDigests of(Map<String, String> states) {
        return new FileDigests(new TreeMap<>(states));
    }

    @Override
    public SortedMap<String, String> states() {
        return sorted(this.states);
    }

    /**
     * Tells whether the same files under another root are in the states of this reading.
     *
     * @param root the project repository root to read the files under
     * @return whether every file of this reading is in the state this reading names
     */
    public boolean seenUnder(Path root) {
        return this.equals(read(root, this.states.keySet()));
    }

    private static SortedMap<String, String> sorted(Map<String, String> states) {
        return Collections.unmodifiableSortedMap(new TreeMap<>(states));
    }
}
