package eu.ciechanowiec.adocent.cli;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Stream;

/**
 * The libraries an archive carries whole, as archives of their own, rather than as entries merged into it.
 *
 * <p>A library offered only under the GNU Lesser General Public License must reach whoever receives
 * adocent as a file they can replace, so the archive carries each such library as the unmodified
 * archive it was published as, and its manifest names each one on the class path at the path it holds
 * inside the archive. The class loader of the application reads those paths relative to the archive on
 * disk and cannot read an archive inside another one. The installer and the runtime image therefore
 * unpack the carried libraries beside the archive once, where the class loader of the application finds
 * them and the startup cache holds their classes.
 *
 * <p>An archive started with nothing beside it unpacks them into a directory of its own instead, and
 * starts adocent in a class loader of its own that reads the archive and the unpacked libraries
 * together. That loader does not delegate to the class loader of the application, which reads the
 * archive too but not the libraries, because the Ruby runtime, the grammar engine and adocent itself
 * find one another's classes through the loader that loaded each of them, and all three have to be the
 * same one.
 *
 * @param archive the archive on disk
 */
record CarriedLibraries(Path archive) {

    private static final String DIRECTORY = "adocent-lib/";

    private static final String NAME = "adocent";

    /**
     * Gives the libraries the archive names on its class path, as paths relative to the archive.
     *
     * <p>Only an entry under the directory the carried libraries are packed in is read, so a class path
     * entry can never name a file outside the directory it is unpacked to.
     *
     * @return the paths, in the order the manifest names them, or an empty list when it names none
     */
    List<String> named() {
        try (JarFile jar = new JarFile(this.archive().toFile())) {
            String classPath = Optional.ofNullable(jar.getManifest()).map(Manifest::getMainAttributes)
                .map(attributes -> attributes.getValue(Attributes.Name.CLASS_PATH)).orElse("");
            return Arrays.stream(classPath.split(" ")).filter(CarriedLibraries::carried).toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Tells whether every library the archive names has been unpacked beside it.
     *
     * @return whether each named library is a file at its path relative to the archive
     */
    boolean unpackedBeside() {
        return Optional.ofNullable(this.archive().toAbsolutePath().getParent())
            .map(directory -> this.named().stream().map(directory::resolve).allMatch(Files::isRegularFile))
            .orElse(false);
    }

    /**
     * Unpacks the libraries the archive names into the given directory, each at its path relative to the
     * archive.
     *
     * <p>Each unpacked file and directory is given to the deletions Java performs as the process ends,
     * after the run has finished with them, the files before the directories that hold them.
     *
     * @param directory the directory the libraries are unpacked into, which exists
     * @return the unpacked libraries, in the order the manifest names them
     * @throws IOException when the archive cannot be read or a library cannot be written
     */
    List<Path> unpackedInto(Path directory) throws IOException {
        directory.toFile().deleteOnExit();
        Path packed = directory.resolve(DIRECTORY);
        Files.createDirectories(packed);
        packed.toFile().deleteOnExit();
        List<Path> unpacked = new ArrayList<>();
        try (JarFile jar = new JarFile(this.archive().toFile())) {
            for (String name : this.named()) {
                unpacked.add(unpacked(jar, name, directory.resolve(name)));
            }
        }
        return List.copyOf(unpacked);
    }

    /**
     * Gives a class loader that reads the archive and the given libraries, and nothing the class loader
     * of the application reads.
     *
     * @param libraries the unpacked libraries
     * @return the class loader, whose parent is the platform class loader
     */
    URLClassLoader loader(List<Path> libraries) {
        URL[] urls = Stream.concat(Stream.of(this.archive()), libraries.stream())
            .map(CarriedLibraries::urlOf).toArray(URL[]::new);
        return new URLClassLoader(NAME, urls, ClassLoader.getPlatformClassLoader());
    }

    private static boolean carried(String entry) {
        return entry.startsWith(DIRECTORY) && entry.length() > DIRECTORY.length()
            && Path.of(entry).normalize().startsWith(DIRECTORY);
    }

    private static Path unpacked(JarFile jar, String name, Path target) throws IOException {
        JarEntry entry = Optional.ofNullable(jar.getJarEntry(name)).orElseThrow(
            () -> new IOException("the archive names %s on its class path but does not carry it".formatted(name))
        );
        try (InputStream content = jar.getInputStream(entry)) {
            Files.copy(content, target);
        }
        target.toFile().deleteOnExit();
        return target;
    }

    private static URL urlOf(Path path) {
        try {
            return path.toUri().toURL();
        } catch (MalformedURLException exception) {
            throw new IllegalArgumentException(exception);
        }
    }
}
