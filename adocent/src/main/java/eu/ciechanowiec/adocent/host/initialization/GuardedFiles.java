package eu.ciechanowiec.adocent.host.initialization;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.guarded.GuardedFile;
import eu.ciechanowiec.adocent.host.guarded.GuardedSettings;
import eu.ciechanowiec.adocent.host.guarded.ignore.IgnoredPaths;
import java.util.List;

/**
 * Every file of a project whose effect adocent guards.
 *
 * @param repository the project the files belong to
 * @param git        the Git that reads those of them that are Git's
 */
public record GuardedFiles(ProjectRepository repository, GitProgram git) {

    /**
     * Stops the run unless every guarded file has its effect.
     *
     * @throws FailedRunException when a part of an effect is missing
     */
    public void verified() {
        this.all().forEach(GuardedFile::verified);
    }

    List<GuardedFile> all() {
        return List.of(
            GuardedSettings.editor(this.repository()),
            GuardedSettings.attributes(this.repository(), this.git()),
            new IgnoredPaths(this.repository(), this.git())
        );
    }
}
