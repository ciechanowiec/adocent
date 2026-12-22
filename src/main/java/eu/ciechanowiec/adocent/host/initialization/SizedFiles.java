package eu.ciechanowiec.adocent.host.initialization;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The regular files of a tree, gathered by directory and by size in one walk.
 *
 * <p>The walk hands every file over together with its attributes, so telling a file from a link and
 * reading its size asks the file system nothing more. A project may archive thousands of files, and
 * asking again for each of them took most of the time their comparison took.
 */
final class SizedFiles implements FileVisitor<Path> {

    private final VerbatimDirectories verbatim;

    private final String placeholder;

    private final Map<Path, Map<Long, Collection<Path>>> found;

    /**
     * Prepares a walk that has found nothing yet.
     *
     * @param verbatim    the directories passed over with everything below them
     * @param placeholder the name of a file that is passed over
     */
    SizedFiles(VerbatimDirectories verbatim, String placeholder) {
        this.verbatim = verbatim;
        this.placeholder = placeholder;
        this.found = new TreeMap<>();
    }

    @Override
    public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
        return this.verbatim.hold(directory) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
        if (attributes.isRegularFile() && !file.endsWith(this.placeholder)) {
            this.found.computeIfAbsent(file.getParent(), _ -> new TreeMap<>())
                .computeIfAbsent(attributes.size(), _ -> new TreeSet<>()).add(file);
        }
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
        throw failure;
    }

    @Override
    public FileVisitResult postVisitDirectory(Path directory, @Nullable IOException failure) throws IOException {
        Optional<IOException> stopped = Optional.ofNullable(failure);
        if (stopped.isPresent()) {
            throw stopped.get();
        }
        return FileVisitResult.CONTINUE;
    }

    /**
     * Gives the files of each directory that holds any, in the order of the directories.
     *
     * @return for each directory, its files of each size, both in ascending order
     */
    Stream<List<List<Path>>> directories() {
        return this.found.values().stream().map(sizes -> sizes.values().stream().map(List::copyOf).toList());
    }
}
