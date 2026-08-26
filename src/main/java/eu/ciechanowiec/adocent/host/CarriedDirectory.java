package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * One directory of resources the adocent JAR carries.
 *
 * <p>A directory is asked for its contents rather than named file by file where the specification
 * says every file under it counts. What sits there is then a property of the build, so adding a
 * file is enough to have it read and no list has to be kept in step with the directory.
 *
 * <p>The JAR runs both as a built archive and as the compiled classes of this build, and a resource
 * directory is therefore reached either through the {@code jar} scheme or through the file system.
 * Both are read the same way, because a JAR is a file system once it is opened as one.
 *
 * @param path the absolute path of the directory inside the JAR
 */
public record CarriedDirectory(String path) {

    private static final String JAR = "jar";

    /**
     * Gives every carried file of the directory whose name ends in a suffix, ordered by name.
     *
     * @param suffix the file name suffix to keep, such as {@code .txt}
     * @return the resources of the directory, in the order their names sort in
     * @throws FailedRunException when the JAR carries no directory at this path
     */
    public List<CarriedResource> files(String suffix) {
        return names(this.located(), suffix).stream()
            .map(name -> new CarriedResource("%s/%s".formatted(this.path(), name)))
            .toList();
    }

    private URI located() {
        URL carried = Optional
            .ofNullable(CarriedDirectory.class.getResource(this.path()))
            .orElseThrow(
                () -> new FailedRunException(
                    "The adocent JAR carries no directory %s".formatted(this.path())
                )
            );
        try {
            return carried.toURI();
        } catch (URISyntaxException exception) {
            throw new FailedRunException(
                "The location of %s is not a URI".formatted(this.path()), exception
            );
        }
    }

    /*
     * Package-private so that both schemes are read by a test that names the location itself. A
     * test cannot otherwise reach the jar scheme, because which of the two the classes of this
     * build are loaded through is decided by the build rather than by the test.
     */
    static List<String> names(URI located, String suffix) {
        return JAR.equals(located.getScheme())
            ? inArchive(located, suffix)
            : listed(Path.of(located), suffix);
    }

    private static List<String> inArchive(URI located, String suffix) {
        try (FileSystem carrier = FileSystems.newFileSystem(located, Map.of())) {
            return listed(carrier.provider().getPath(located), suffix);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(located), exception);
        }
    }

    private static List<String> listed(Path directory, String suffix) {
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.map(entry -> entry.getFileName().toString())
                .filter(name -> name.endsWith(suffix))
                .sorted()
                .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException("Listing %s failed".formatted(directory), exception);
        }
    }
}
