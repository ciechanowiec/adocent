package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/**
 * One file under {@code initialization/} inside the adocent JAR.
 *
 * <p>The resource is the authority on what a controlled file holds, so it can both write itself into
 * the project repository and say whether a file there still matches it. Writing goes through a staged
 * file beside the target and one move, so a reader never sees a half-written file.
 *
 * <p>The staged file is a path adocent writes, so it passes project path safety in its own right
 * rather than on the strength of the target it was derived from. A path already inside the repository
 * says nothing about the one beside it, and a symbolic link waiting under the staged name would carry
 * the write out of the repository while every check on the target still passed.
 *
 * @param path the path of the resource under {@code initialization/}, which is also the path of the
 *             file it supplies relative to the project repository root
 */
record InitializationResource(String path) {

    private static final String ROOT = "/initialization/";

    private static final String STAGED_SUFFIX = ".adocent-tmp";

    void copiedTo(ProjectRepository repository, SafePath target) {
        Path written = target.value();
        Path staged = repository.required(
            written.resolveSibling(written.getFileName() + STAGED_SUFFIX)
        ).value();
        try {
            Files.write(staged, this.content());
            Files.move(
                staged, written,
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
            );
        } catch (IOException exception) {
            discarded(staged);
            throw new UncheckedIOException("Writing %s failed".formatted(this.path()), exception);
        }
    }

    /*
     * Takes the staged file away from a write that failed. The layout names the file it was staged
     * for and nothing else, so a staged file left lying is a file of the .adocent directory that the
     * layout does not name, which is a foreign file, and adocent neither writes nor deletes those.
     * The failure already on its way out is the one the run reports, so a cleanup that cannot finish
     * says nothing over it.
     */
    private static void discarded(Path staged) {
        try {
            Files.deleteIfExists(staged);
        } catch (IOException _) {
            // The failure the run is already reporting is the one worth reading.
        }
    }

    boolean matches(Path target) {
        return Files.isRegularFile(target) && this.sameBytesAs(target);
    }

    private boolean sameBytesAs(Path target) {
        try {
            return Arrays.equals(this.content(), Files.readAllBytes(target));
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(this.path()), exception);
        }
    }

    private byte[] content() {
        return new CarriedResource(ROOT + this.path()).bytes();
    }
}
