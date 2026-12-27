package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The plugin run by Maven in a project of its own.
 */
class LintMojoIT {

    private static final String CLEAN = "README.adoc";

    private static final String FAULTY = "faulty.adoc";

    /*
     * The local repository holds no project file of the application, so a build that asked for one would
     * say that it is missing.
     */
    @Test
    void passesACleanDocumentWithoutReadingTheProjectFileOfALibrary(@TempDir Path workspace) {
        SampleBuild.Outcome outcome = SampleBuild.linting(workspace, CLEAN).verified(Map.of());
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("No findings in " + CLEAN), outcome.output());
        assertFalse(outcome.output().contains("POM for"), outcome.output());
    }

    @SneakyThrows
    @Test
    void lintsEveryDocumentBeforeItFailsTheBuild(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.linting(workspace, FAULTY, CLEAN);
        String starter = Files.readString(build.project().resolve(CLEAN));
        Files.writeString(build.project().resolve(FAULTY), starter + "\nSee xref:#absent[the absent section].\n");
        SampleBuild.Outcome outcome = build.verified(Map.of());
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("Markup.XrefTargets"), outcome.output());
        assertTrue(outcome.output().contains("No findings in " + CLEAN), outcome.output());
        assertTrue(outcome.output().contains("adocent found errors in " + FAULTY + " "), outcome.output());
    }

    @Test
    void saysThatADocumentCouldNotBeLinted(@TempDir Path workspace) {
        SampleBuild.Outcome outcome = SampleBuild.linting(workspace, "absent.adoc").verified(Map.of());
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("adocent could not lint absent.adoc"), outcome.output());
        assertFalse(outcome.output().contains("adocent found errors"), outcome.output());
    }

    @SneakyThrows
    @Test
    void refusesALibraryThatIsNotTheOneAdocentWasReleasedWith(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.linting(workspace, CLEAN);
        Files.writeString(build.installed("adocent-models", ".jar"), "altered", StandardOpenOption.APPEND);
        SampleBuild.Outcome outcome = build.verified(Map.of());
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("eu.ciechanowiec:adocent-models:jar:"), outcome.output());
        assertFalse(outcome.output().contains("findings in"), outcome.output());
    }

    /*
     * Java writes that its smallest heap exceeds its largest one to standard output, and ends with the exit
     * code of a lint that found an error. Maven itself is started with a heap large enough for both.
     */
    @Test
    void doesNotBlameTheDocumentWhenJavaCannotStart(@TempDir Path workspace) {
        SampleBuild.Outcome outcome = SampleBuild.linting(workspace, CLEAN)
            .verified(Map.of("JAVA_TOOL_OPTIONS", "-Xms3g"));
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("adocent could not lint " + CLEAN), outcome.output());
        assertFalse(outcome.output().contains("adocent found errors"), outcome.output());
    }

    /*
     * The document has an error, so only a lint that did not run lets the build pass.
     */
    @SneakyThrows
    @ParameterizedTest
    @ValueSource(strings = {"-DskipTests", "-Dmaven.test.skip=true"})
    void lintsNothingWhenTheBuildSkipsItsTests(String option, @TempDir Path workspace) {
        SampleBuild build = SampleBuild.linting(workspace, FAULTY);
        Files.writeString(build.project().resolve(FAULTY), "no title\n");
        SampleBuild.Outcome outcome = build.verified(Map.of(), option);
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("The lint of adocent is skipped"), outcome.output());
    }

    /*
     * The machine may have no installed launcher, so the build names a command that needs none.
     */
    @SneakyThrows
    @Test
    void namesTheGoalThatPutsTheProjectInOrder(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.linting(workspace, CLEAN);
        Files.writeString(build.project().resolve(".gitattributes"), "*.java text\n");
        SampleBuild.Outcome outcome = build.verified(Map.of());
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("Run '" + SampleBuild.INIT_COMMAND + "' in "), outcome.output());
        assertFalse(outcome.output().contains("adocent init"), outcome.output());
        assertEquals(0, build.ran(Map.of(), "adocent:init").code());
        assertEquals(0, build.verified(Map.of()).code());
    }

    @SneakyThrows
    @Test
    void showsTheFindingsThatFailAQuietBuild(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.linting(workspace, FAULTY);
        String starter = Files.readString(build.project().resolve(CLEAN));
        Files.writeString(build.project().resolve(FAULTY), starter + "\nSee xref:#absent[the absent section].\n");
        SampleBuild.Outcome outcome = build.verified(Map.of(), "--quiet");
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("Markup.XrefTargets"), outcome.output());
    }
}
