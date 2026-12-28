package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The goal that exports documents, run by Maven in a project of its own.
 */
class ConvertMojoIT {

    private static final String DOCUMENT = "README.adoc";

    private static final String NESTED = "docs/manual.adoc";

    private static final String OUTPUT = "target/adocent";

    /*
     * An export checks nothing, so a build that skips its tests still writes it.
     */
    @SneakyThrows
    @Test
    void exportsEveryDocumentIntoItsFolderBelowTheBuildDirectory(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.exporting(workspace, "docx", DOCUMENT, NESTED);
        Files.createDirectory(build.project().resolve("docs"));
        Files.copy(build.project().resolve(DOCUMENT), build.project().resolve(NESTED));
        SampleBuild.Outcome outcome = build.ran(Map.of(), "package", "-DskipTests");
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(OUTPUT + "/README.docx")), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(OUTPUT + "/docs/manual.docx")), outcome.output());
        assertFalse(Files.exists(build.project().resolve("README.docx")));
    }

    @SneakyThrows
    @Test
    void exportsEveryDocumentAPatternMatches(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.exporting(workspace, "docx", "docs/*.adoc");
        Files.createDirectory(build.project().resolve("docs"));
        Files.copy(build.project().resolve(DOCUMENT), build.project().resolve(NESTED));
        SampleBuild.Outcome outcome = build.ran(Map.of(), "package", "-DskipTests");
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(OUTPUT + "/docs/manual.docx")), outcome.output());
        assertFalse(Files.exists(build.project().resolve(OUTPUT + "/README.docx")), outcome.output());
    }

    @SneakyThrows
    @Test
    void exportsNothingWhenTheLintFindsAnError(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.exporting(workspace, "docx", DOCUMENT);
        String starter = Files.readString(build.project().resolve(DOCUMENT));
        Files.writeString(build.project().resolve(DOCUMENT), starter + "\nSee xref:#absent[the absent section].\n");
        SampleBuild.Outcome outcome = build.ran(Map.of(), "package");
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("adocent found errors in " + DOCUMENT), outcome.output());
        assertFalse(Files.exists(build.project().resolve(OUTPUT)));
    }

    /*
     * The project declares no format, so the one on the command line is what the goal reads.
     */
    @Test
    void exportsOnRequestInTheFormatsOfTheCommandLine(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.linting(workspace, DOCUMENT);
        SampleBuild.Outcome outcome = build.ran(Map.of(), "adocent:convert", "-Dadocent.formats=pdf,docx");
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(OUTPUT + "/README.pdf")), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(OUTPUT + "/README.docx")), outcome.output());
    }

    /*
     * Maven keeps the link in every path it derives from the project file it was given.
     */
    @SneakyThrows
    @Test
    void exportsAProjectNamedThroughALink(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.exporting(workspace, "docx", DOCUMENT);
        Path link = Files.createSymbolicLink(workspace.resolve("link"), build.project());
        SampleBuild.Outcome outcome = build.ran(
            Map.of(), "package", "--file", link.resolve("pom.xml").toString()
        );
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(OUTPUT + "/README.docx")), outcome.output());
    }

    @Test
    void failsTheBuildWhenADocumentCannotBeExported(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.exporting(workspace, "html", DOCUMENT);
        SampleBuild.Outcome outcome = build.ran(Map.of(), "package");
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("adocent could not convert " + DOCUMENT), outcome.output());
        assertTrue(outcome.output().contains("cannot be written to"), outcome.output());
    }
}
