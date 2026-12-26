package eu.ciechanowiec.adocent.maven;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.jar.JarFile;

/**
 * The lock the archive of the application carries, which names every library the application runs with.
 *
 * @param libraries the libraries, in the order of the class path
 */
record LibraryLock(List<LockedLibrary> libraries) {

    private static final String ENTRY = "META-INF/adocent/libraries.lock";

    LibraryLock {
        libraries = List.copyOf(libraries);
    }

    /**
     * Reads the lock an archive carries.
     *
     * @param archive the archive of the application
     * @return the lock
     */
    static LibraryLock of(Path archive) {
        try (
            JarFile jar = new JarFile(archive.toFile());
            InputStream lock = jar.getInputStream(
                Optional.ofNullable(jar.getJarEntry(ENTRY)).orElseThrow(
                    () -> new IllegalStateException("%s carries no %s".formatted(archive, ENTRY))
                )
            )
        ) {
            return new LibraryLock(
                new String(lock.readAllBytes(), StandardCharsets.UTF_8).lines().map(LockedLibrary::of).toList()
            );
        } catch (IOException exception) {
            throw new UncheckedIOException("The lock of %s could not be read".formatted(archive), exception);
        }
    }
}
