package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The document path an invocation wrote, resolved to a path adocent is allowed to touch.
 *
 * <p>Resolution is where a written path meets the three boundaries of the tool. It has to belong to a
 * Git repository, it has to pass project path safety inside that repository, and it has to name a
 * document rather than a directory or a file of another kind. A path failing any boundary stops the
 * run rather than reaching the command that asked for it.
 *
 * @param workingDirectory the directory a relative path on the command line is resolved against
 */
record DocumentArgument(Path workingDirectory) {

    private static final String SUFFIX = ".adoc";

    SafePath resolved(String written) {
        Path candidate = this.workingDirectory().resolve(written);
        return document(ProjectRepository.requiredAt(candidate).required(candidate));
    }

    /*
     * A document is one AsciiDoc file, so a directory carrying documents is not one of them and a
     * file of another kind is not one either. The suffix is read after the file type, because the
     * name of a directory says nothing about what the directory holds.
     */
    private static SafePath document(SafePath candidate) {
        Path path = candidate.value();
        if (Files.isDirectory(path)) {
            throw new FailedRunException(
                "The path %s names a directory, where a document is one .adoc file".formatted(path)
            );
        }
        if (!path.getFileName().toString().endsWith(SUFFIX)) {
            throw new FailedRunException(
                "The path %s names no document, because a document filename ends in %s"
                    .formatted(path, SUFFIX)
            );
        }
        return candidate;
    }
}
