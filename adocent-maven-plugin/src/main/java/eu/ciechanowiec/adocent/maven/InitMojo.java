package eu.ciechanowiec.adocent.maven;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import javax.inject.Inject;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.repository.RemoteRepository;
import org.jspecify.annotations.Nullable;

/**
 * Sets a writing project up in the directory Maven runs in, or synchronizes its project files.
 *
 * <p>The goal does what the command {@code adocent init} does there. It runs once for a build of several
 * modules and needs no project file.
 */
@Mojo(name = "init", aggregator = true, requiresProject = false, threadSafe = true)
public final class InitMojo extends AbstractMojo {

    private final RepositorySystem repositories;

    @Parameter(defaultValue = "${session.executionRootDirectory}", readonly = true, required = true)
    private @Nullable String directory;

    @Parameter(defaultValue = "${plugin.version}", readonly = true, required = true)
    private @Nullable String version;

    @Parameter(defaultValue = "${repositorySystemSession}", readonly = true, required = true)
    private @Nullable RepositorySystemSession session;

    @Parameter(defaultValue = "${project.remotePluginRepositories}", readonly = true, required = true)
    private @Nullable List<RemoteRepository> remotes;

    /**
     * Receives the resolver that fetches the application and its libraries.
     *
     * @param repositories the artifact resolver of Maven
     */
    @Inject
    public InitMojo(RepositorySystem repositories) {
        this.repositories = repositories;
    }

    @Override
    public void execute() throws MojoExecutionException {
        ResolvedFiles files = new ResolvedFiles(
            this.repositories, Objects.requireNonNull(this.session), Objects.requireNonNull(this.remotes)
        );
        ProcessEnding ending = new Application(files, Objects.requireNonNull(this.version))
            .startedIn(Path.of(Objects.requireNonNull(this.directory))).ended("init");
        ending.output().lines().forEach(this.getLog()::info);
        ending.diagnostics().lines().forEach(ending.completed() ? this.getLog()::warn : this.getLog()::error);
        if (!ending.completed()) {
            throw new MojoExecutionException("adocent could not initialize " + this.directory);
        }
    }
}
