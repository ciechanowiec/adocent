package eu.ciechanowiec.adocent.standalone;

import eu.ciechanowiec.adocent.cli.Adocent;
import eu.ciechanowiec.adocent.cli.ExitCode;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

/**
 * The entry point the archive names, which starts adocent with the libraries the archive carries whole.
 *
 * <p>Where the carried libraries are unpacked beside the archive, as the installer leaves them, the
 * class loader of the application already reads them and adocent is started in it.
 * Anywhere else, they are unpacked into a directory of their own among the temporary files of the
 * process, and adocent is started in a class loader that reads them, as {@link CarriedLibraries}
 * explains. A run started from compiled classes rather than from the archive reads every library from
 * the class path and is started in the class loader of the application as well.
 *
 * <p>Nothing here looks a name up or loads a library, so adocent still confines the lookups of the
 * process before anything else does, and an archive that cannot unpack its libraries ends the run with
 * the one diagnostic a run that does not finish writes.
 */
@UtilityClass
public final class Bootstrap {

    private static final String UNPACKED = "adocent-lib-";

    private static final String RUN = "exitCodeOf";

    static void main(String[] args) {
        System.exit(exitCodeOf(loader(), Adocent.class.getName(), args));
    }

    /**
     * Gives the class loader adocent is started in for this process, from where its classes were read
     * and the temporary directory of the process.
     *
     * @return the class loader, or an empty result when the carried libraries could not be unpacked,
     *         which has been reported on standard error
     */
    static Optional<ClassLoader> loader() {
        return loaderFor(
            Bootstrap.class.getProtectionDomain().getCodeSource(), Path.of(System.getProperty("java.io.tmpdir")),
            System.err
        );
    }

    /**
     * Runs the named class in the given class loader, or ends the run as failed where there is none.
     *
     * @param loader     the class loader the class is read from, or nothing where the carried libraries
     *                   could not be unpacked, which has already been reported
     * @param entryPoint the binary name of the class whose {@code exitCodeOf} is run
     * @param args       the argument vector as the operating system delivered it
     * @return the exit code the run produced, or the failure exit code where there was no class loader
     */
    static int exitCodeOf(Optional<ClassLoader> loader, String entryPoint, String... args) {
        return loader.map(found -> started(found, entryPoint, args)).orElse(ExitCode.FAILED.code());
    }

    /**
     * Gives the class loader adocent is started in.
     *
     * @param source      where the classes of adocent were read from, which a class loader may not say
     * @param temporary   the directory the temporary files of the process go to
     * @param diagnostics the stream a failure to unpack the carried libraries is reported to, in one line
     * @return the class loader of the application where it reads every library, a class loader of its own
     *         reading the unpacked libraries otherwise, or an empty result when they could not be unpacked
     */
    static Optional<ClassLoader> loaderFor(@Nullable CodeSource source, Path temporary, PrintStream diagnostics) {
        return archiveOf(source).map(CarriedLibraries::new).filter(libraries -> !libraries.unpackedBeside())
            .map(libraries -> unpacked(libraries, temporary, diagnostics))
            .orElseGet(() -> Optional.of(Bootstrap.class.getClassLoader()));
    }

    /**
     * Gives the archive classes were read from, when they were read from one.
     *
     * @param source where the classes were read from, which a class loader may not say
     * @return the archive, or an empty result when the classes were read from a directory or from
     *         nowhere the class loader names
     */
    static Optional<Path> archiveOf(@Nullable CodeSource source) {
        return Optional.ofNullable(source).map(CodeSource::getLocation)
            .filter(location -> "file".equals(location.getProtocol())).flatMap(Bootstrap::pathOf)
            .filter(Files::isRegularFile);
    }

    /**
     * Runs the public {@code exitCodeOf} of the named class, read through the given class loader, which
     * every class the run loads is then read through as well.
     *
     * @param loader     the class loader the class is read from
     * @param entryPoint the binary name of the class whose {@code exitCodeOf} is run
     * @param args       the argument vector as the operating system delivered it
     * @return the exit code the run produced
     * @throws IllegalStateException when the loader holds no such class or method, or the run throws
     */
    static int started(ClassLoader loader, String entryPoint, String... args) {
        Thread.currentThread().setContextClassLoader(loader);
        try {
            return (int) Class.forName(entryPoint, true, loader).getMethod(RUN, String[].class)
                .invoke(null, (Object) args);
        } catch (InvocationTargetException exception) {
            throw new IllegalStateException(exception.getCause());
        } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Optional<ClassLoader> unpacked(
        CarriedLibraries libraries, Path temporary, PrintStream diagnostics
    ) {
        try {
            Path directory = Files.createTempDirectory(temporary, UNPACKED);
            return Optional.of(libraries.loader(libraries.unpackedInto(directory)));
        } catch (IOException exception) {
            diagnostics.printf(
                "The run did not finish: the libraries the archive carries could not be unpacked into %s: %s%n",
                temporary, exception.getMessage()
            );
            return Optional.empty();
        }
    }

    private static Optional<Path> pathOf(URL location) {
        try {
            return Optional.of(Path.of(location.toURI()));
        } catch (URISyntaxException _) {
            return Optional.empty();
        }
    }
}
