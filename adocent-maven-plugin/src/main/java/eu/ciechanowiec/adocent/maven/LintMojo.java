package eu.ciechanowiec.adocent.maven;

import java.io.File;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.repository.RemoteRepository;
import org.jspecify.annotations.Nullable;

/**
 * Lints AsciiDoc documents and fails the build when a document has an error.
 *
 * <p>Each document is linted as the command {@code adocent lint} lints it, by the application of the
 * version this plugin has, and every document is linted before the build fails.
 */
@Mojo(name = "lint", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public final class LintMojo extends AbstractMojo {

    private final RepositorySystem repositories;

    /**
     * The paths of the documents, relative to the directory of the module.
     */
    @Parameter(defaultValue = "README.adoc", required = true)
    private @Nullable List<String> documents;

    @Parameter(defaultValue = "${project.basedir}", readonly = true, required = true)
    private @Nullable File directory;

    /**
     * Whether the build skips its tests, and therefore the lint as well. The property
     * {@code maven.test.skip} counts when {@code skipTests} is not set.
     */
    @Parameter(property = "skipTests", defaultValue = "${maven.test.skip}")
    private boolean skipTests;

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
    public LintMojo(RepositorySystem repositories) {
        this.repositories = repositories;
    }

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        if (this.skipTests) {
            this.getLog().info("The lint of adocent is skipped, because this build skips its tests");
            return;
        }
        this.linted();
    }

    private void linted() throws MojoExecutionException, MojoFailureException {
        ResolvedFiles files = new ResolvedFiles(
            this.repositories, Objects.requireNonNull(this.session), Objects.requireNonNull(this.remotes)
        );
        ApplicationProcess process = new Application(files, Objects.requireNonNull(this.version))
            .startedIn(Objects.requireNonNull(this.directory).toPath());
        List<LintReport> reports = Objects.requireNonNull(this.documents).stream()
            .map(document -> new LintReport(document, process.ended("lint", document))).toList();
        reports.forEach(report -> report.loggedTo(this.getLog()));
        String unfinished = named(reports, LintReport::unfinished);
        if (!unfinished.isEmpty()) {
            throw new MojoExecutionException("adocent could not lint " + unfinished);
        }
        String faulty = named(reports, LintReport::faulty);
        if (!faulty.isEmpty()) {
            throw new MojoFailureException("adocent found errors in " + faulty);
        }
    }

    private static String named(List<LintReport> reports, Predicate<LintReport> ending) {
        return reports.stream().filter(ending).map(LintReport::document).collect(Collectors.joining(", "));
    }
}
