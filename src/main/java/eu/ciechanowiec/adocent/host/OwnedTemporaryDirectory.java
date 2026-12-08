package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

/**
 * The temporary directory the launcher made for one run, which the run removes as it ends.
 *
 * <p>The libraries a run carries leave files among the temporary files of the process that they do not
 * always remove. The model runtime unpacks its native libraries into a directory of its own and asks
 * for the directory to be removed before the libraries in it, which leaves the directory behind empty
 * on every run that recognizes text. A run stopped by force leaves whatever the Ruby runtime of the
 * AsciiDoc parser had unpacked as well.
 *
 * <p>Java fixes the directory its temporary files go to when it starts, so a run cannot move them
 * anywhere once it is running. The launcher therefore makes a directory for each run and starts Java
 * with it as {@code java.io.tmpdir}, and names it a second time in {@value #PROPERTY}, which says the
 * run owns it. A run that owns its temporary directory removes the whole of it as the process ends,
 * however the run itself ended. A directory is removed only where both properties name it, so a run
 * started any other way never removes a directory it was merely handed.
 *
 * <p>The Ruby runtime unpacks the Java libraries it loads from the archive into a directory of its own
 * and removes that directory in a shutdown hook of its own, which fails when the directory is already
 * gone as it starts. Shutdown hooks run at the same time, so a run that owns its temporary directory
 * hands the Ruby runtime a directory of its own inside it and leaves that one to the Ruby runtime.
 * What the Ruby runtime leaves of it, and the owned directory itself, are removed in the deletions
 * Java performs once every shutdown hook has finished.
 */
@UtilityClass
public final class OwnedTemporaryDirectory {

    /**
     * The system property by which the launcher hands a run the temporary directory it owns.
     */
    public static final String PROPERTY = "adocent.temporary";

    /**
     * The system property that names the directory the Ruby runtime unpacks Java libraries under.
     */
    public static final String RUBY_PROPERTY = "jruby.ji.nested.jar.tmpdir";

    private static final String TEMPORARY = "java.io.tmpdir";

    private static final String RUBY = "ruby";

    private static final int PASSES = 3;

    /**
     * Arranges for the temporary directory the run owns to be removed as the process ends.
     *
     * <p>The removal runs as the process shuts down, alongside the other work done then, so it leaves
     * alone a file that something else has already removed. The Ruby runtime is pointed at its own
     * directory inside the owned one before it starts, and that directory and the owned one are given
     * to the deletions Java performs after the shutdown hooks, the inner one to go first.
     */
    public static void removedOnExit() {
        Properties properties = System.getProperties();
        owned(properties.getProperty(PROPERTY, ""), properties.getProperty(TEMPORARY, "")).ifPresent(
            directory -> arranged(directory, properties, Runtime.getRuntime()::addShutdownHook)
        );
    }

    /**
     * Arranges the removal of an owned directory with the properties and shutdown hooks it is given.
     *
     * @param directory  the owned directory
     * @param properties the properties the Ruby runtime reads the directory of its own from
     * @param hooks      what registers the removal as a shutdown hook
     */
    static void arranged(Path directory, Properties properties, Consumer<Thread> hooks) {
        Path ruby = unpacked(directory);
        properties.setProperty(RUBY_PROPERTY, ruby.toString());
        directory.toFile().deleteOnExit();
        ruby.toFile().deleteOnExit();
        hooks.accept(removal(directory));
    }

    /**
     * Gives the work that removes the directory a run owns, not yet started.
     *
     * @param declared  the directory the launcher declared the run owns, or nothing where it declared none
     * @param temporary the directory the temporary files of the process go to
     * @return the thread that removes the owned directory, or an empty result when the run owns none
     */
    static Optional<Thread> removal(String declared, String temporary) {
        return owned(declared, temporary).map(OwnedTemporaryDirectory::removal);
    }

    private static Thread removal(Path directory) {
        return Thread.ofVirtual().name("adocent-temporary").unstarted(() -> removed(directory));
    }

    /**
     * Gives the directory inside an owned one that the Ruby runtime unpacks Java libraries under.
     *
     * @param directory the owned directory
     * @return the directory left to the Ruby runtime
     */
    static Path unpacked(Path directory) {
        return directory.resolve(RUBY);
    }

    /**
     * Gives the directory a run owns, which is the one both properties name.
     *
     * @param declared  the directory the launcher declared the run owns, or nothing where it declared none
     * @param temporary the directory the temporary files of the process go to
     * @return the owned directory, or an empty result when the run owns none
     */
    static Optional<Path> owned(String declared, String temporary) {
        return Optional.of(declared)
            .filter(name -> !name.isBlank())
            .map(Path::of)
            .filter(directory -> directory.equals(Path.of(temporary)));
    }

    /**
     * Removes a directory with everything in it, deepest first, apart from the directory left to the
     * Ruby runtime.
     *
     * <p>The libraries remove files of their own in the same directory while the process shuts down,
     * so a file can be gone by the time it is reached, and one can appear after a directory was
     * read. A file already gone is passed over, and the directory is gone through again while it is
     * still there, a fixed number of times. A file that cannot be removed is left where it is, and so
     * is the directory holding it. The run has ended by the time this is asked, so there is nobody
     * left to tell. The directory left to the Ruby runtime is passed over with everything in it, and so
     * the directory holding it stays as well until the deletions after the shutdown hooks.
     *
     * @param directory the directory to remove
     */
    static void removed(Path directory) {
        Removal removal = new Removal(unpacked(directory));
        for (int pass = 0; pass < PASSES && Files.exists(directory); pass++) {
            try {
                Files.walkFileTree(directory, removal);
            } catch (IOException _) {
                // The visitor answers every failure itself, so nothing reaches here but a failure to start.
            }
        }
    }

    /**
     * Deletes each file and each directory once it has been gone through, and passes over whatever
     * cannot be read or deleted and the directory another owner removes.
     */
    private static final class Removal implements FileVisitor<Path> {

        private final Path passedOver;

        private Removal(Path passedOver) {
            this.passedOver = passedOver;
        }

        @Override
        public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
            return directory.equals(this.passedOver) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
            deleted(file);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException failure) {
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult postVisitDirectory(Path directory, @Nullable IOException failure) {
            deleted(directory);
            return FileVisitResult.CONTINUE;
        }

        private static void deleted(Path path) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException _) {
                // A file that cannot be removed is left, and with it the directories above it.
            }
        }
    }
}
