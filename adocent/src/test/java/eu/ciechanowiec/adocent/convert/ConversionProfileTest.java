package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.pdf.StyledEngine;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

/**
 * What a conversion writes for each conversion profile, and which attributes win where a profile and
 * the document both set one.
 */
class ConversionProfileTest {

    private static final String FIXTURE = "fixture.adoc";

    private static final String PICTURE = "picture.png";

    private static final String EXTERNAL = "External text.";

    private static final String INTERNAL = "Internal text.";

    private static final String PROFILE_DATE = "Revision October 2026.";

    private static final String PROFILES = """
        convert:
          profiles:
            external:
              attributes:
                external: ""
                revdate: October 2026
                toc-title: Overview
            print:
              attributes:
                print: ""
        """;

    private static final String PRECEDENCE = """
        = Profile Precedence
        :revdate: 2020-01-01
        :toc:
        :external!:

        == Body

        ifdef::external[]
        External text.
        endif::[]
        ifndef::external[]
        Internal text.
        endif::[]

        :revdate: 2021-01-01

        Revision {revdate}.
        """;

    @Test
    void writesTheOutputsWithoutAProfileAndOfEveryProfileForEveryFormat(@TempDir Path root) {
        SafePath document = fixture(root, PROFILES);
        new ConversionRun(ProjectRuleSet.of(root), document).produced(
            EnumSet.allOf(OutputFormat.class), OutputPlacement.beside()
        );
        assertEquals(
            List.of(
                "fixture-external.docx", "fixture-external.html", "fixture-external.pdf", "fixture-print.docx",
                "fixture-print.html", "fixture-print.pdf", "fixture.docx", "fixture.html", "fixture.pdf"
            ),
            outputs(root)
        );
    }

    @Test
    void writesOnlyTheRequestedFormatsForEveryProfile(@TempDir Path root) {
        SafePath document = fixture(root, PROFILES);
        new ConversionRun(ProjectRuleSet.of(root), document).produced(
            Set.of(OutputFormat.HTML), OutputPlacement.beside()
        );
        assertEquals(List.of("fixture-external.html", "fixture-print.html", "fixture.html"), outputs(root));
    }

    @Test
    void writesOnlyTheOutputsWithoutAProfileWhereNoneIsDeclared(@TempDir Path root) {
        SafePath document = fixture(root, "convert:\n  profiles: {}\n");
        new ConversionRun(ProjectRuleSet.of(root), document).produced(
            Set.of(OutputFormat.HTML), OutputPlacement.beside()
        );
        assertEquals(List.of("fixture.html"), outputs(root));
    }

    @Test
    void namesTheOutputOfADocumentWhoseNameCarriesALanguageAfterTheLanguage(@TempDir Path root) {
        ConvertWorkspace workspace = workspace(root, PROFILES);
        SafePath document = workspace.written("report.pl.adoc", "= Raport\n\nTreść raportu.\n");
        new ConversionRun(ProjectRuleSet.of(root), document).produced(
            Set.of(OutputFormat.HTML), OutputPlacement.beside()
        );
        assertEquals(List.of("report.pl-external.html", "report.pl-print.html", "report.pl.html"), outputs(root));
    }

    @Test
    void setsTheProfileAttributesOverEveryDeclarationOfTheDocument(@TempDir Path root) {
        converted(root, Set.of(OutputFormat.HTML));
        String profiled = text(root.resolve("document-external.html"));
        assertTrue(profiled.contains(EXTERNAL), profiled);
        assertFalse(profiled.contains(INTERNAL), profiled);
        assertTrue(profiled.contains(PROFILE_DATE), profiled);
        assertTrue(profiled.contains("October 2026"), profiled);
        assertFalse(profiled.contains("2020-01-01"), profiled);
        assertTrue(profiled.contains("<div id=\"toctitle\">Overview</div>"), profiled);
    }

    @Test
    void leavesTheOutputWithoutAProfileToTheDeclarationsOfTheDocument(@TempDir Path root) {
        converted(root, Set.of(OutputFormat.HTML));
        String plain = text(root.resolve("document.html"));
        assertTrue(plain.contains(INTERNAL), plain);
        assertFalse(plain.contains(EXTERNAL), plain);
        assertTrue(plain.contains("Revision 2021-01-01."), plain);
        assertFalse(plain.contains("Overview"), plain);
        assertFalse(text(root.resolve("document-print.html")).contains(EXTERNAL));
    }

    @Test
    @SneakyThrows
    void setsTheProfileAttributesInThePdf(@TempDir Path root) {
        ConvertWorkspace workspace = converted(root, Set.of(OutputFormat.PDF));
        Files.move(
            root.resolve("document-external.pdf"), root.resolve("document.pdf"), StandardCopyOption.REPLACE_EXISTING
        );
        StyledEngine.engine().requiring(workspace.carried("metadata.rb").value().toString());
        String text = new ObjectMapper().readTree(text(root.resolve("metadata.json"))).get("text").asString();
        assertTrue(text.contains(EXTERNAL), text);
        assertFalse(text.contains(INTERNAL), text);
        assertTrue(text.contains(PROFILE_DATE), text);
    }

    @Test
    void setsTheProfileAttributesInTheDocbookTheDocxIsWrittenFrom(@TempDir Path root) {
        ConvertWorkspace workspace = workspace(root, PROFILES);
        SafePath input = workspace.written(PRECEDENCE);
        Map<String, String> attributes = Map.of("external", "", "revdate", "October 2026");
        String docbook = new DocbookText(
            new SourceDocument(input, Language.ENGLISH, attributes),
            new CitationTree(
                new CitationReading(
                    new DocumentParse(workspace.repository(), input, Language.ENGLISH, attributes).parsed()
                )
            )
        ).rendered();
        assertTrue(docbook.contains(EXTERNAL), docbook);
        assertFalse(docbook.contains(INTERNAL), docbook);
        assertTrue(docbook.contains(PROFILE_DATE), docbook);
    }

    private static ConvertWorkspace converted(Path root, Set<OutputFormat> formats) {
        ConvertWorkspace workspace = workspace(root, PROFILES);
        SafePath input = workspace.written(PRECEDENCE);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(formats, OutputPlacement.beside());
        return workspace;
    }

    private static SafePath fixture(Path root, String configuration) {
        ConvertWorkspace workspace = workspace(root, configuration);
        workspace.carried(PICTURE);
        return workspace.carried(FIXTURE);
    }

    @SneakyThrows
    private static ConvertWorkspace workspace(Path root, String configuration) {
        Path file = root.resolve(".adocent").resolve("adocent.yaml");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "version: " + new JarVersion().reported() + "\n" + configuration);
        return ConvertWorkspace.at(root);
    }

    /*
     * The names of the files a conversion writes, sorted so that the expectation does not depend on
     * the order the directory lists them in.
     */
    private static List<String> outputs(Path root) {
        try (Stream<Path> files = Files.list(root)) {
            return files.map(file -> file.getFileName().toString())
                .filter(name -> name.matches(".*\\.(html|pdf|docx)"))
                .sorted()
                .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @SneakyThrows
    private static String text(Path file) {
        return Files.readString(file);
    }
}
