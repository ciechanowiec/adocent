package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;

/**
 * The document path an invocation wrote, resolved to a path adocent is allowed to touch.
 *
 * <p>Resolution is where a written path meets the two boundaries of the tool. It has to belong to a
 * Git repository, and it has to pass project path safety inside that repository. A path failing
 * either boundary stops the run rather than reaching the command that asked for it.
 *
 * @param workingDirectory the directory a relative path on the command line is resolved against
 */
record DocumentArgument(Path workingDirectory) {

    SafePath resolved(String written) {
        Path candidate = this.workingDirectory().resolve(written);
        return ProjectRepository.requiredAt(candidate).required(candidate);
    }
}
