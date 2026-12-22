package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The arguments the installed launcher hands java, read from a java that records them.
 */
class LauncherArgumentsTest {

    private static final String BANNER = "openjdk 25.0.1 2025-09-16";

    private static final String RELEASE_JAR = "the JAR of the latest release";

    /*
     * The options the launcher starts every run with, ahead of the JAR. None of them limits the
     * compiler, because the runs read a cache trained with these same options.
     */
    private static final List<String> OPTIONS = List.of("-Xmx2g", "--sun-misc-unsafe-memory-access=allow");

    /*
     * The temporary directory the launcher makes for each run, named twice: once as the directory the
     * temporary files of the process go to and once as the one the run owns. Its name is random, so
     * it is read as one of these once it is found to lie in the temporary directory of the account.
     */
    private static final String TEMPORARY_PROPERTY = "-Djava.io.tmpdir=";

    private static final String OWNED_PROPERTY = "-Dadocent.temporary=";

    private static final List<String> TEMPORARY = List.of(TEMPORARY_PROPERTY, OWNED_PROPERTY);

    /*
     * The installer asks the launcher for its version, then trains the cache through it with a lint
     * of the guideline of a project initialized for that, then asks it for the completion script. The
     * runs that start once the cache is there read it, and the ones before it name none.
     */
    @Test
    void writesALauncherThatForwardsEveryArgumentToTheJar(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        RecordingProgram java = RecordingProgram.java(sandbox.tools(), BANNER, 0);
        sandbox.install(sandbox.elsewhere());
        sandbox.launch(List.of("lint", "README.adoc"), "");
        String jar = sandbox.jar().toString();
        List<String> cached = List.of(
            "-XX:AOTCache=" + cache(sandbox), "-Xlog:aot*=off", "-Xlog:cds*=off"
        );
        assertEquals(
            across(
                List.of("--version", "-XshowSettings:properties", "-version"),
                OPTIONS, TEMPORARY, List.of("-jar", jar, "--version"),
                OPTIONS, TEMPORARY, List.of("-jar", jar, "init"),
                OPTIONS, TEMPORARY, List.of("-jar", jar, "lint", "README-guideline-writing.adoc", "--json"),
                OPTIONS, TEMPORARY, cached, List.of("-jar", jar, "completion"),
                OPTIONS, TEMPORARY, cached, List.of("-jar", jar, "lint", "README.adoc")
            ),
            java.recorded().stream().map(argument -> temporaryOf(argument, sandbox)).toList()
        );
    }

    /*
     * The options are the same whatever a command does and however its format is written, so every run
     * matches the cache the installer trained.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "convert README.adoc --to pdf",
            "convert README.adoc -tpdf",
            "convert a.adoc --to html --to pdf",
            "convert README.adoc --to html",
            "convert pdf --to docx",
            "lint --to pdf",
            "lint README.adoc",
            "watch README.adoc"
        }
    )
    void writesALauncherThatStartsEveryCommandWithTheSameOptions(String command, @TempDir Path root) {
        assertLaunched(command, root);
    }

    private static String temporaryOf(String argument, InstallerSandbox sandbox) {
        return Stream.of(TEMPORARY_PROPERTY, OWNED_PROPERTY)
            .filter(argument::startsWith)
            .filter(property -> Path.of(argument.substring(property.length())).startsWith(sandbox.temporary()))
            .findFirst()
            .orElse(argument);
    }

    /*
     * Installs, launches one command and compares what the launcher handed java with its options,
     * the temporary directory, the cache and the JAR followed by every argument of the command.
     */
    private static void assertLaunched(String command, Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root);
        RecordingProgram.curl(sandbox.tools(), RELEASE_JAR);
        RecordingProgram java = RecordingProgram.java(sandbox.tools(), BANNER, 0);
        sandbox.install(sandbox.elsewhere());
        int installed = java.recorded().size();
        List<String> arguments = List.of(command.split(" "));
        sandbox.launch(arguments, "");
        List<String> recorded = java.recorded();
        assertEquals(
            across(
                OPTIONS, TEMPORARY,
                List.of("-XX:AOTCache=" + cache(sandbox), "-Xlog:aot*=off", "-Xlog:cds*=off"),
                List.of("-jar", sandbox.jar().toString()), arguments
            ),
            recorded.subList(installed, recorded.size()).stream().map(argument -> temporaryOf(argument, sandbox))
                .toList()
        );
    }

    private static Path cache(InstallerSandbox sandbox) {
        return sandbox.home().resolve(".local").resolve("share").resolve("adocent").resolve("adocent.aot");
    }

    @SafeVarargs
    private static List<String> across(List<String>... runs) {
        return Stream.of(runs).flatMap(List::stream).toList();
    }
}
