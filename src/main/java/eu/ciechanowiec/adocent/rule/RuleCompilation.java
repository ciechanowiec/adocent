package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.jspecify.annotations.Nullable;

/**
 * One compilation of every custom rule file of a project repository.
 *
 * <p>The files are compiled together and in one step, because a rule may mention a class another
 * rule file declares. Nothing is on the classpath but the adocent JAR, and every adocent package in
 * it but the custom rule API is hidden from the compilation, so importing one is a compilation error.
 * The release is fixed at the version the specification names rather than taken from whichever
 * compiler is running.
 *
 * <p>The class files go to a temporary directory of the process rather than into the project
 * repository, because a run writes nothing into a repository it was asked only to read. The
 * directory outlives the compilation, because a class that a rule first mentions inside its check is
 * loaded only once that check runs, and it is removed when the process ends.
 *
 * @param repository the project repository the rules belong to, used to state a path in a diagnostic
 * @param sources    the rule files to compile, in the order they are compiled
 */
record RuleCompilation(ProjectRepository repository, List<SafePath> sources) {

    private static final String RELEASE = "25";

    private static final String NO_COMPILER = "The runtime carries no Java compiler, so no custom rule can be compiled";

    private static final String FAILED = "Compiling the custom rules failed";

    RuleCompilation {
        sources = List.copyOf(sources);
    }

    /**
     * Compiles the rule files and gives the loader the compiled classes are read from.
     *
     * <p>A repository that keeps no custom rule is compiled by doing nothing, because a compilation
     * task that is given no file to compile is an error rather than an empty result. The loader is
     * dedicated to the run, and it delegates to the loader of adocent itself for everything it does
     * not hold. What a rule can reach is settled by the compilation, which sees no adocent package but
     * the custom rule API.
     *
     * @return the loader holding the compiled classes
     * @throws FailedRunException when the runtime carries no compiler or the compilation fails
     */
    ClassLoader loaded() {
        return this.sources().isEmpty() ? Rule.class.getClassLoader() : this.compiled();
    }

    /*
     * Everything that reads or writes a file happens in one attempt, so that a compilation that
     * cannot be carried out fails in one way rather than in four.
     */
    private ClassLoader compiled() {
        JavaCompiler compiler = Optional.ofNullable(ToolProvider.getSystemJavaCompiler())
            .orElseThrow(() -> new FailedRunException(NO_COMPILER));
        DiagnosticCollector<JavaFileObject> reported = new DiagnosticCollector<>();
        try (
            StandardJavaFileManager reading = compiler.getStandardFileManager(
                reported, Locale.ROOT, StandardCharsets.UTF_8
            )
        ) {
            Path output = Files.createTempDirectory("adocent-rules");
            this.performed(compiler, reading, output, reported);
            return loading(removedOnExit(output));
        } catch (IOException exception) {
            throw new UncheckedIOException(FAILED, exception);
        }
    }

    private void performed(
        JavaCompiler compiler, StandardJavaFileManager reading, Path output,
        DiagnosticCollector<JavaFileObject> reported
    ) {
        Iterable<? extends JavaFileObject> units = reading.getJavaFileObjectsFromPaths(
            this.sources().stream().map(SafePath::value).toList()
        );
        JavaFileManager hiding = new ApiOnlyFiles(reading).reading();
        boolean compiled = compiler.getTask(
            new StringWriter(), hiding, reported, options(output), List.of(), units
        ).call();
        if (!compiled) {
            throw new FailedRunException(this.refusal(reported));
        }
    }

    private static List<String> options(Path output) {
        return List.of(
            "--release", RELEASE, "-proc:none", "-classpath", classpath(), "-d", output.toString()
        );
    }

    /*
     * The JAR that adocent itself runs from is the only entry. It holds every adocent package, and the
     * file manager the compilation reads through hides all of them but the custom rule API.
     */
    private static String classpath() {
        CodeSource carrying = Rule.class.getProtectionDomain().getCodeSource();
        try {
            return Path.of(carrying.getLocation().toURI()).toString();
        } catch (URISyntaxException _) {
            throw new FailedRunException(
                "The adocent JAR is at %s, which is not a path a compilation can read".formatted(
                    carrying.getLocation()
                )
            );
        }
    }

    /*
     * The directory is named before the files it holds, so the removal that ends the process takes
     * the files first and the directory they were left in after them.
     */
    private static Path removedOnExit(Path output) throws IOException {
        try (Stream<Path> written = Files.walk(output)) {
            written.map(Path::toFile).forEach(File::deleteOnExit);
        }
        return output;
    }

    /*
     * The loader stays open, because a class a rule first mentions inside its check is read only when
     * that check runs. A directory this process has just made always names a URL, so a refusal here
     * reports the runtime rather than anything a rule author wrote.
     */
    private static ClassLoader loading(Path output) {
        try {
            return new URLClassLoader(new URL[] {output.toUri().toURL()}, Rule.class.getClassLoader());
        } catch (MalformedURLException exception) {
            throw new UncheckedIOException(FAILED, exception);
        }
    }

    private String refusal(DiagnosticCollector<JavaFileObject> reported) {
        return reported.getDiagnostics().stream()
            .filter(problem -> problem.getKind() == Diagnostic.Kind.ERROR)
            .map(this::located)
            .collect(Collectors.joining("; ", FAILED + ": ", ""));
    }

    private String located(Diagnostic<? extends @Nullable JavaFileObject> problem) {
        return Optional.ofNullable(problem.getSource())
            .map(
                source -> "%s:%d:%d: ".formatted(
                    this.relative(source), problem.getLineNumber(), problem.getColumnNumber()
                )
            )
            .orElse("")
            + problem.getMessage(Locale.ROOT);
    }

    private String relative(FileObject source) {
        return this.repository().root().relativize(Path.of(source.toUri())).toString();
    }
}
