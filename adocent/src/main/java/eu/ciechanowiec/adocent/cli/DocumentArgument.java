package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * The document path an invocation wrote, resolved to a path adocent is allowed to touch.
 *
 * <p>Resolution is where a written path meets the boundaries of the tool. It has to belong to a Git
 * repository, it has to pass project path safety inside that repository, it has to name something
 * that is there, and it has to name a document rather than a directory or a file of another kind.
 * A path failing any boundary stops the run rather than reaching the command that asked for it.
 *
 * @param workingDirectory the directory a relative path on the command line is resolved against
 */
record DocumentArgument(Path workingDirectory) {

    private static final String SUFFIX = ".adoc";

    /*
     * Whether the path is there is asked after project path safety, so a path passing through a
     * symbolic link is named for that rather than for what the link leads to. It is also asked when no
     * repository owns the path, because a missing document in a missing directory would otherwise be
     * reported as a path outside every Git repository.
     */
    SafePath resolved(String written) {
        Path candidate = this.workingDirectory().resolve(written);
        if (ProjectRepository.discoveredFrom(candidate).isEmpty()) {
            this.present(candidate);
        }
        SafePath safe = ProjectRepository.requiredAt(candidate).required(candidate);
        this.present(safe.value());
        return this.document(safe);
    }

    private void present(Path path) {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new FailedRunException("No file exists at %s".formatted(this.shown(path)));
        }
    }

    /*
     * A document is one AsciiDoc file, so a directory carrying documents is not one of them and a
     * file of another kind is not one either. The suffix is read after the file type, because the
     * name of a directory says nothing about what the directory holds.
     */
    private SafePath document(SafePath candidate) {
        Path path = candidate.value();
        if (Files.isDirectory(path)) {
            throw new FailedRunException(
                "%s is a directory, but a document is one %s file".formatted(this.shown(path), SUFFIX)
            );
        }
        if (!path.getFileName().toString().endsWith(SUFFIX)) {
            throw new FailedRunException(
                "%s is not an AsciiDoc document, because its name does not end in %s"
                    .formatted(this.shown(path), SUFFIX)
            );
        }
        return candidate;
    }

    /**
     * Resolves a written path the way the document path is resolved.
     *
     * @param written the path as it was written, relative to the working directory when not absolute
     * @return the path, absolute and normalized
     */
    Path absolute(String written) {
        return this.workingDirectory().resolve(written).toAbsolutePath().normalize();
    }

    /**
     * Writes paths the way the invocation reads them, relative to the directory it was made in.
     *
     * @return the writer of paths for this invocation
     */
    ShownPath shown() {
        return new ShownPath(this.workingDirectory().toAbsolutePath().normalize());
    }

    private String shown(Path path) {
        return this.shown().of(path);
    }
}
