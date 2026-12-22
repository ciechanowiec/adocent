package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The requirement that no two files beside each other in a directory hold the same bytes.
 *
 * <p>Two such files are one image or one archived source under two names, and a later change to one
 * of them leaves the other behind. Identical files in different directories remain allowed, so only
 * the files of one directory are compared with each other, in that directory and in every directory
 * below it.
 *
 * <p>Sizes are compared first, so the contents of a file are read only when another file beside it
 * has the same size. Each {@code .gitkeep} keeps its directory in Git rather than holding a resource,
 * so it is passed over. A symbolic link is neither compared nor followed.
 *
 * <p>A directory the project keeps verbatim is passed over with everything below it, because its files
 * repeat each other by the design of whoever produced them.
 *
 * @param repository the writing project whose paths the failure names
 * @param verbatim   the directories whose files are not compared
 */
record SiblingContents(ProjectRepository repository, VerbatimDirectories verbatim) {

    private static final String PLACEHOLDER = ".gitkeep";

    private static final String READING_FAILED = "Reading the project directory %s failed";

    /**
     * Compares the files of each directory of a tree with each other.
     *
     * @param tree the directory whose own files and whose subdirectories' files are compared
     * @throws FailedRunException when two files of one directory hold identical bytes
     */
    void verified(Path tree) {
        try (Stream<Path> paths = Files.walk(tree)) {
            paths.filter(path -> Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS))
                .filter(directory -> !this.verbatim().hold(directory))
                .sorted()
                .forEach(this::compared);
        } catch (IOException exception) {
            throw new UncheckedIOException(READING_FAILED.formatted(tree), exception);
        }
    }

    private void compared(Path directory) {
        files(directory).stream()
            .collect(Collectors.groupingBy(SiblingContents::size, TreeMap::new, Collectors.toList()))
            .values().stream()
            .filter(sameSize -> sameSize.size() > 1)
            .flatMap(sameSize -> identical(sameSize).stream())
            .filter(copies -> copies.size() > 1)
            .min(Comparator.comparing(List::getFirst))
            .ifPresent(this::refused);
    }

    private static List<Path> files(Path directory) {
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                .filter(path -> !PLACEHOLDER.equals(path.getFileName().toString()))
                .sorted()
                .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(READING_FAILED.formatted(directory), exception);
        }
    }

    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the project file %s failed".formatted(file), exception);
        }
    }

    /*
     * Files of one size fall into groups of identical bytes. Each file joins the first group whose
     * first file it matches, so every group keeps the sorted order the files arrived in.
     */
    private static List<List<Path>> identical(List<Path> sameSize) {
        List<List<Path>> groups = new ArrayList<>();
        sameSize.forEach(
            file -> groups.stream()
                .filter(group -> same(group.getFirst(), file))
                .findFirst()
                .ifPresentOrElse(group -> group.add(file), () -> groups.add(new ArrayList<>(List.of(file))))
        );
        return groups;
    }

    private static boolean same(Path first, Path second) {
        try {
            return Files.mismatch(first, second) < 0;
        } catch (IOException exception) {
            throw new UncheckedIOException(
                "Comparing the project files %s and %s failed".formatted(first, second), exception
            );
        }
    }

    private void refused(List<Path> copies) {
        List<String> named = copies.stream()
            .map(this.repository().root()::relativize)
            .map(Path::toString)
            .toList();
        String listed = String.join(", ", named.subList(0, named.size() - 1)) + " and " + named.getLast();
        throw new FailedRunException(
            "The files %s hold identical bytes. Keep one of them and reference it wherever another one is used"
                .formatted(listed)
        );
    }
}
