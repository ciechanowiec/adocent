package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Optional;

/**
 * One file under {@code initialization/} inside the adocent JAR.
 *
 * <p>The resource is the authority on what a controlled file holds, so it can both write itself into
 * the project repository and say whether a file there still matches it. Writing goes through a staged
 * file beside the target and one move, so a reader never sees a half-written file.
 *
 * @param path the path of the resource under {@code initialization/}, which is also the path of the
 *             file it supplies relative to the project repository root
 */
record InitializationResource(String path) {

    private static final String ROOT = "/initialization/";

    private static final String STAGED_SUFFIX = ".adocent-tmp";

    void copiedTo(Path target) {
        Path staged = target.resolveSibling(target.getFileName() + STAGED_SUFFIX);
        try {
            Files.write(staged, this.content());
            Files.move(
                staged, target,
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
            );
        } catch (IOException exception) {
            throw new UncheckedIOException("Writing %s failed".formatted(this.path()), exception);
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
        URL located = Optional.ofNullable(this.getClass().getResource(ROOT + this.path()))
            .orElseThrow(
                () -> new FailedRunException(
                    "The adocent JAR carries no initialization resource %s".formatted(this.path())
                )
            );
        try (InputStream source = located.openStream()) {
            return source.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(this.path()), exception);
        }
    }
}
