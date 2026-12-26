package eu.ciechanowiec.adocent.maven;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.aether.artifact.DefaultArtifact;

/**
 * One version of the application, as Maven repositories hold it.
 *
 * @param files   the files the application and its libraries are resolved to
 * @param version the version of the application
 */
record Application(ResolvedFiles files, String version) {

    private static final String COORDINATES = "eu.ciechanowiec:adocent:jar:";

    /**
     * Resolves the application and every library its lock names, and checks each library against the lock.
     *
     * <p>The application stands first, because it carries a resource it gives precedence over the one of
     * the same name in a library.
     *
     * @return the class path the application is started with
     */
    String classPath() {
        Path archive = this.files().of(List.of(new DefaultArtifact(COORDINATES + this.version()))).getFirst();
        List<LockedLibrary> locked = LibraryLock.of(archive).libraries();
        List<Path> libraries = this.files().of(locked.stream().map(LockedLibrary::artifact).toList());
        for (int index = 0; index < locked.size(); index++) {
            locked.get(index).verified(libraries.get(index));
        }
        return Stream.concat(Stream.of(archive), libraries.stream()).map(Path::toString)
            .collect(Collectors.joining(File.pathSeparator));
    }
}
