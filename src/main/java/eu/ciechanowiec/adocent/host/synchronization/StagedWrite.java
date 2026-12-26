package eu.ciechanowiec.adocent.host.synchronization;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One write of a project file that a reader never sees half done.
 *
 * <p>The bytes go to a staged file beside the target first and reach the target in one move. The
 * staged file is a path adocent writes, so it passes project path safety in its own right rather than
 * on the strength of the target it was derived from. A path already inside the repository says nothing
 * about the one beside it, and a symbolic link waiting under the staged name would carry the write out
 * of the repository while every check on the target still passed.
 *
 * @param repository the repository the target belongs to
 * @param target     the verified path the bytes are written to
 */
public record StagedWrite(ProjectRepository repository, SafePath target) {

    /**
     * Writes the bytes to a staged file beside the target and moves it over the target, so the target
     * never holds a partial write.
     *
     * @param content the bytes to write
     * @param name    how a failure names the file
     * @throws UncheckedIOException when the bytes cannot be written
     */
    public void written(byte[] content, String name) {
        Path written = this.target().value();
        StagedPath path = new StagedPath(written);
        Path staged = this.repository().required(path.value()).value();
        try {
            Files.write(staged, content);
            path.moved();
        } catch (IOException exception) {
            path.discarded();
            throw new UncheckedIOException("Writing %s failed".formatted(name), exception);
        }
    }
}
