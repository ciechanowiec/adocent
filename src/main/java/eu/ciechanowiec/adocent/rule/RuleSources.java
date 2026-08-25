package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The custom rule files a project repository holds, in the order they are compiled.
 *
 * <p>The specification lets the rules directory hold nothing but {@code .java} files and no
 * subdirectory at all, and it is initialization that puts the one exception there: the directory is
 * kept in Git by a {@code .gitkeep} file that every lint run also verifies as a controlled file.
 * Refusing that file would make an initialized repository fail its own lint, so the rule reads as
 * ranging over the files an author adds, and {@code .gitkeep} is the single name passed over.
 *
 * @param repository the project repository the rules belong to
 */
public record RuleSources(ProjectRepository repository) {

    private static final String DIRECTORY = ".adocent/rules";

    private static final String SUFFIX = ".java";

    private static final String KEPT = ".gitkeep";

    /**
     * Gives the custom rule files, ordered by file name.
     *
     * <p>Alphabetical order is the compilation order the specification fixes, so it is settled here
     * rather than left to whatever order the file system happens to answer with.
     *
     * @return the rule files of the repository, in alphabetical order of file name
     * @throws FailedRunException when the directory holds a subdirectory or a file that is neither a
     *                            rule nor the kept placeholder
     */
    public List<SafePath> files() {
        List<Path> entries = this.entries();
        entries.forEach(RuleSources::refused);
        return entries.stream()
            .filter(entry -> entry.getFileName().toString().endsWith(SUFFIX))
            .map(this.repository()::required)
            .toList();
    }

    private List<Path> entries() {
        Path directory = this.repository().required(this.repository().root().resolve(DIRECTORY)).value();
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> listed = Files.list(directory)) {
            return listed.sorted(Comparator.comparing(entry -> entry.getFileName().toString())).toList();
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(DIRECTORY), exception);
        }
    }

    private static void refused(Path entry) {
        String name = entry.getFileName().toString();
        if (Files.isDirectory(entry)) {
            throw new FailedRunException(
                "%s holds the subdirectory %s, and it may hold none".formatted(DIRECTORY, name)
            );
        }
        if (!name.endsWith(SUFFIX) && !KEPT.equals(name)) {
            throw new FailedRunException(
                "%s holds %s, which is not a custom rule file".formatted(DIRECTORY, name)
            );
        }
    }
}
