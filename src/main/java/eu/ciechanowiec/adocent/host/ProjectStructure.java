package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The required directories and files of a writing project.
 *
 * <p>Only directories the catalog closes are enumerated. Resource directories retain their required
 * files while their other contents belong to the author and are not traversed by this check.
 *
 * @param repository the writing project whose layout lint requires
 */
record ProjectStructure(ProjectRepository repository) {

    private static final String VOCABULARY = ".adocent/vocabulary.txt";

    /**
     * Verifies required path types and rejects extra entries in closed directories.
     *
     * @throws FailedRunException when a required path is missing, unsafe, or has the wrong type,
     *                            or a closed directory contains an extra entry
     */
    void verified() {
        ProjectLayout layout = new ProjectLayout();
        layout.directories().forEach(this::directory);
        layout.requiredFiles().forEach(this::file);
        layout.optionalDirectories().forEach(this::optionalDirectory);
        layout.closedDirectories().forEach(relative -> this.closed(relative, layout));
    }

    private void directory(String relative) {
        if (!Files.isDirectory(this.path(relative))) {
            throw missing(relative, "directory");
        }
    }

    private void file(String relative) {
        Path path = this.path(relative);
        if (VOCABULARY.equals(relative) && Files.notExists(path)) {
            throw new MissingVocabulary(path).failure();
        }
        if (!Files.isRegularFile(path)) {
            throw missing(relative, "regular file");
        }
    }

    private void optionalDirectory(String relative) {
        if (Files.exists(this.repository().root().resolve(relative), LinkOption.NOFOLLOW_LINKS)) {
            this.directory(relative);
        }
    }

    private void closed(String relative, ProjectLayout layout) {
        Path directory = this.path(relative);
        Set<Path> permitted = Stream.of(layout.directories(), layout.optionalDirectories(), layout.requiredFiles())
            .flatMap(List::stream)
            .map(this.repository().root()::resolve)
            .filter(path -> directory.equals(path.getParent()))
            .collect(Collectors.toSet());
        try (Stream<Path> entries = Files.list(directory)) {
            entries.sorted().filter(path -> !permitted.contains(path)).findFirst().ifPresent(
                path -> {
                    throw new FailedRunException(
                        ("The project layout does not allow %s. Remove it or move it into a resource directory "
                            + "that allows additional entries").formatted(this.repository().root().relativize(path))
                    );
                }
            );
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the project directory %s failed".formatted(directory), exception);
        }
    }

    private Path path(String relative) {
        return this.repository().required(this.repository().root().resolve(relative)).value();
    }

    private static FailedRunException missing(String relative, String kind) {
        return new FailedRunException(
            "The project layout requires %s to be a %s. Restore that path. Run 'adocent init'"
                .formatted(relative, kind)
        );
    }
}
