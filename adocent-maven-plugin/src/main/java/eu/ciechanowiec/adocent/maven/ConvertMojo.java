package eu.ciechanowiec.adocent.maven;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.inject.Inject;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.jspecify.annotations.Nullable;

/**
 * Exports AsciiDoc documents to PDF and DOCX files.
 *
 * <p>Each document is exported as the command {@code adocent convert} exports it, by the application of
 * the version this plugin has. The files keep the folders of their documents below the output directory.
 */
@Mojo(name = "convert", defaultPhase = LifecyclePhase.PACKAGE, threadSafe = true)
public final class ConvertMojo extends AbstractMojo {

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
     * The formats each document is exported to: {@code pdf}, {@code docx}, or both.
     */
    @Parameter(property = "adocent.formats", required = true)
    private @Nullable List<String> formats;

    /**
     * The directory the files are written to, inside the writing project the documents belong to.
     */
    @Parameter(defaultValue = "${project.build.directory}/adocent", required = true)
    private @Nullable File outputDirectory;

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
    public ConvertMojo(RepositorySystem repositories) {
        this.repositories = repositories;
    }

    @Override
    public void execute() throws MojoExecutionException {
        List<String> chosen = this.module()
            .documents(Objects.requireNonNull(this.documents), this.runOnlyAtExecutionRoot);
        if (chosen.isEmpty()) {
            this.getLog().info("adocent has no document to convert in this module");
        } else {
            this.exported(chosen);
        }
    }

    private BuiltModule module() {
        return new BuiltModule(
            Objects.requireNonNull(this.project), this.repositories, Objects.requireNonNull(this.session)
        );
    }

    private void exported(List<String> chosen) throws MojoExecutionException {
        ApplicationProcess process = this.module().process(this.getPluginContext());
        String failed = chosen.stream()
            .filter(document -> !this.converted(process, document)).collect(Collectors.joining(", "));
        if (!failed.isEmpty()) {
            throw new MojoExecutionException("adocent could not convert " + failed);
        }
    }

    /*
     * Maven can name the module through a symbolic link, which adocent follows in no path it is given. The
     * path from the module to the directory holds no such link.
     */
    private Path output() {
        return Path.of(".").resolve(
            this.module().directory().relativize(Objects.requireNonNull(this.outputDirectory).toPath())
        );
    }

    private boolean converted(ApplicationProcess process, String document) {
        Stream<String> requested = Objects.requireNonNull(this.formats).stream()
            .flatMap(format -> Stream.of("--to", format));
        ProcessEnding ending = process.ended(
            Stream.concat(
                Stream.of("convert", document, "--output-directory", this.output().toString()), requested
            ).toArray(String[]::new)
        );
        ending.loggedTo(this.getLog());
        return ending.completed();
    }
}
