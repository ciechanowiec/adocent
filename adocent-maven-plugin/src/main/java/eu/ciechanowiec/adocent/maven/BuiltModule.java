package eu.ciechanowiec.adocent.maven;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;

/**
 * The module a goal runs in, and what Maven offers the goal there.
 *
 * @param project      the module
 * @param repositories the artifact resolver of Maven
 * @param session      the resolver session of the build
 */
record BuiltModule(MavenProject project, RepositorySystem repositories, RepositorySystemSession session) {

    Path directory() {
        return this.project().getBasedir().toPath();
    }

    /**
     * Gives the documents a goal reads in this module.
     *
     * @param named      the paths and patterns the build names them by
     * @param onlyAtRoot whether the goal reads documents only in the project Maven was started in
     * @return their paths, which are none in a module that leaves them to that project
     */
    List<String> documents(List<String> named, boolean onlyAtRoot) {
        return onlyAtRoot && !this.project().isExecutionRoot() ? List.of()
            : new NamedDocuments(this.directory(), named).paths();
    }

    /**
     * Resolves the application and gives the process its commands run in.
     *
     * @param context what Maven tells the goal about itself
     * @return the process, which starts in the directory of the module
     */
    ApplicationProcess process(Map<?, ?> context) {
        ResolvedFiles files = new ResolvedFiles(
            this.repositories(), this.session(), this.project().getRemotePluginRepositories()
        );
        return Application.of(files, context).startedIn(this.directory());
    }
}
