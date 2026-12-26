package eu.ciechanowiec.adocent.host.synchronization;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * The staged name beside a path, under which its new content is made before it reaches the path in one move.
 *
 * @param target the path the staged content is meant for
 */
public record StagedPath(Path target) {

    private static final String SUFFIX = ".adocent-tmp";

    /**
     * Gives the path the content is staged at.
     *
     * @return the path beside the target
     */
    public Path value() {
        return this.target().resolveSibling(this.target().getFileName() + SUFFIX);
    }

    /**
     * Moves the staged content over the target in one step.
     *
     * @throws IOException when the staged content cannot be moved
     */
    public void moved() throws IOException {
        Files.move(
            this.value(), this.target(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
        );
    }

    /**
     * Takes the staged content away from a write that failed.
     *
     * <p>The layout names the target and nothing beside it, so staged content left lying is a file the
     * layout does not name, and adocent neither writes nor deletes those. The failure already on its way
     * out is the one the run reports, so a cleanup that cannot finish says nothing over it.
     */
    public void discarded() {
        try {
            Files.deleteIfExists(this.value());
        } catch (IOException _) {
            // The failure the run is already reporting is the one worth reading.
        }
    }
}
