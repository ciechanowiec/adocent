package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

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

    /**
     * Compares the files of each directory of a tree with each other.
     *
     * @param tree the directory whose own files and whose subdirectories' files are compared
     * @throws FailedRunException when two files of one directory hold identical bytes
     */
    void verified(Path tree) {
        SizedFiles sized = new SizedFiles(this.verbatim(), PLACEHOLDER);
        try {
            Files.walkFileTree(tree, sized);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the project directory %s failed".formatted(tree), exception);
        }
        sized.directories().forEach(this::compared);
    }

    private void compared(Collection<List<Path>> sizes) {
        sizes.stream()
            .filter(sameSize -> sameSize.size() > 1)
            .flatMap(sameSize -> identical(sameSize).stream())
            .filter(copies -> copies.size() > 1)
            .min(Comparator.comparing(List::getFirst))
            .ifPresent(this::refused);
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
