package eu.ciechanowiec.adocent.maven;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.jspecify.annotations.Nullable;

/**
 * Lints AsciiDoc documents and fails the build when a document has an error.
 *
 * <p>Each document is linted as the command {@code adocent lint} lints it, by the application of the
 * version this plugin has, and every document is linted before the build fails.
 */
@Mojo(name = "lint", defaultPhase = LifecyclePhase.TEST, threadSafe = true)
public final class LintMojo extends AbstractMojo {

    private final RepositorySystem repositories;

    /**
     * The documents, each by its path relative to the directory of the module or by a pattern. In a pattern,
     * {@code *} and {@code ?} stand for characters of one name, and {@code **} for any number of directories.
     * It matches the files that Git doesn't ignore, and may match none.
     */
    @Parameter(defaultValue = "README.adoc", required = true)
    private @Nullable List<String> documents;

    /**
     * Whether the goal runs only in the project Maven was started in, and so once in a build of several
     * modules.
     */
    @Parameter(defaultValue = "false")
    private boolean runOnlyAtExecutionRoot;

    /**
     * Whether the build skips its tests, and therefore the lint as well. The property
     * {@code maven.test.skip} counts when {@code skipTests} is not set.
     */
    @Parameter(property = "skipTests", defaultValue = "${maven.test.skip}")
    private boolean skipTests;

    /**
     * Whether a document with an error fails the build. A lint that cannot finish always fails it.
     */
    @Parameter(defaultValue = "true")
    private boolean failOnError;

    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private @Nullable MavenProject project;

    @Parameter(defaultValue = "${repositorySystemSession}", readonly = true, required = true)
    private @Nullable RepositorySystemSession session;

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
        List<String> chosen = this.module()
            .documents(Objects.requireNonNull(this.documents), this.runOnlyAtExecutionRoot);
        if (chosen.isEmpty()) {
            this.getLog().info("adocent has no document to lint in this module");
        } else {
            this.linted(chosen);
        }
    }

    private BuiltModule module() {
        return new BuiltModule(
            Objects.requireNonNull(this.project), this.repositories, Objects.requireNonNull(this.session)
        );
    }

    private void linted(List<String> chosen) throws MojoExecutionException, MojoFailureException {
        ApplicationProcess process = this.module().process(this.getPluginContext());
        List<LintReport> reports = chosen.stream()
            .map(document -> new LintReport(document, process.ended("lint", document))).toList();
        this.logged(reports);
        String unfinished = named(reports, LintReport::unfinished);
        if (!unfinished.isEmpty()) {
            throw new MojoExecutionException("adocent could not lint " + unfinished);
        }
        String faulty = named(reports, LintReport::faulty);
        if (!faulty.isEmpty()) {
            this.failed("adocent found errors in " + faulty);
        }
    }

    private void failed(String reason) throws MojoFailureException {
        if (this.failOnError) {
            throw new MojoFailureException(reason);
        }
        this.getLog().warn(reason + ", which does not fail this build");
    }

    /*
     * A problem of the whole project ends the lint of every document in the same way, so it is written once.
     */
    private void logged(List<LintReport> reports) {
        Set<ProcessEnding> written = new HashSet<>();
        reports.stream().filter(report -> written.add(report.ending()))
            .forEach(report -> report.loggedTo(this.getLog()));
    }

    private static String named(List<LintReport> reports, Predicate<LintReport> ending) {
        return reports.stream().filter(ending).map(LintReport::document).collect(Collectors.joining(", "));
    }
}
