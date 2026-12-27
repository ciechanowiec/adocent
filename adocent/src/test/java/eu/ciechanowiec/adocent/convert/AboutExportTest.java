package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.ConfiguredLanguage;
import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.convert.tree.ExportTree;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * About-section policy in HTML and in the native DocBook input to DOCX.
 */
class AboutExportTest {

    private static final String INTRODUCTION = """
        = Export Policy
        :toc:
        :sectnums:

        == Content

        The public content stays.

        ----
        == About the Document
        A displayed example stays.
        ----

        === About the Document

        The nested namesake stays.

        """;

    private static final String ABOUT = """
        == About the Document

        Private authoring instructions.

        === Authoring Details

        Private subsection instructions.

        """;

    private static final String BIBLIOGRAPHY = """
        [bibliography]
        == Sources

        * [[[reference]]] A retained reference.

        """;

    private static final String FOOTER = """
        ifdef::backend-html5[]
        ++++
        <div id="retained-footer">The footer stays.</div>
        ++++
        endif::[]
        """;

    private static final String FRAGMENTS = "document:\n  htmlFooter: |-\n" + FOOTER.indent(4);

    @ParameterizedTest
    @ValueSource(strings = {"", "convert: {}\n", "convert:\n  includeAbout: false\n"})
    @SneakyThrows
    void omitsAboutByDefaultAndWhenExplicitlyExcluded(String setting, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String source = INTRODUCTION + ABOUT + BIBLIOGRAPHY + FOOTER;
        SafePath input = workspace.written(source);
        for (String output : converted(workspace, input, FRAGMENTS + setting)) {
            assertFalse(output.contains("Private authoring instructions."), output);
            assertFalse(output.contains("Authoring Details"), output);
            assertFalse(output.contains("_about_the_document_2"), output);
            assertTrue(output.contains("The public content stays."), output);
            assertTrue(output.contains("A displayed example stays."), output);
            assertTrue(output.contains("The nested namesake stays."), output);
            assertTrue(output.contains("A retained reference."), output);
        }
        assertTrue(Files.readString(root.resolve("document.html")).contains("retained-footer"));
        assertEquals(source, Files.readString(input.value()));
    }

    @Test
    @SneakyThrows
    void includesAboutWhenEnabledWithoutLeakingTheEarlierExclusion(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(INTRODUCTION + ABOUT + FOOTER);
        List<String> excluded = converted(workspace, input, FRAGMENTS);
        List<String> included = converted(workspace, input, FRAGMENTS + "convert:\n  includeAbout: true\n");
        assertTrue(excluded.stream().noneMatch(output -> output.contains("Private authoring instructions.")));
        for (String output : included) {
            assertTrue(output.contains("Private authoring instructions."), output);
            assertTrue(output.contains("Authoring Details"), output);
        }
        assertTrue(Files.readString(root.resolve("document.html")).contains("href=\"#_about_the_document_2\""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", BIBLIOGRAPHY})
    @SneakyThrows
    void preservesTheFooterWithOrWithoutAFollowingBibliography(String bibliography, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(INTRODUCTION + ABOUT + bibliography + FOOTER);
        String html = converted(workspace, input, FRAGMENTS).getFirst();
        assertTrue(html.contains("retained-footer"), html);
        assertFalse(html.contains("Private subsection instructions."), html);
    }

    @ParameterizedTest
    @ValueSource(strings = {"document.adoc", "document.pl.adoc"})
    @SneakyThrows
    void resolvesCustomAndPolishHeadingsInIncludedFiles(String name, @TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String heading = name.endsWith(".pl.adoc") ? "O dokumencie" : "Production Notes";
        String about = "[[authoring]]\n" + ABOUT.replace("About the Document", heading);
        SafePath included = workspace.written("parts/about.adoc", about);
        SafePath input = workspace.written("nested/" + name, INTRODUCTION + "include::../parts/about.adoc[]\n");
        String configuration = """
            document:
              about: |-
                == Production Notes

                Private authoring instructions.
            languages:
              pl:
                document:
                  about: |-
                    == O dokumencie

                    Private authoring instructions.
            """;
        for (String output : converted(workspace, input, configuration)) {
            assertFalse(output.contains(heading), output);
            assertFalse(output.contains("Private authoring instructions."), output);
            assertTrue(output.contains("The nested namesake stays."), output);
        }
        assertEquals(about, Files.readString(included.value()));
        assertTrue(Files.readString(input.value()).contains("include::../parts/about.adoc[]"));
    }

    @Test
    void leavesADocumentWithoutTheConfiguredSectionIntact(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(INTRODUCTION + BIBLIOGRAPHY);
        for (String output : converted(workspace, input, "")) {
            assertTrue(output.contains("The public content stays."), output);
            assertTrue(output.contains("A retained reference."), output);
        }
    }

    @Test
    void renumbersSectionsAfterTheExcludedSection(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath input = workspace.written(INTRODUCTION + ABOUT + "== Following Section\n\nPublic text.\n");
        String html = converted(workspace, input, "").getFirst();
        assertTrue(html.contains("<h2 id=\"_following_section\">2. Following Section</h2>"), html);
        assertTrue(html.contains("href=\"#_following_section\">2. Following Section</a>"), html);
    }

    @SneakyThrows
    private static List<String> converted(ConvertWorkspace workspace, SafePath input, String yaml) {
        String configuration = "version: " + new JarVersion().reported() + "\n" + yaml;
        workspace.written(".adocent/adocent.yaml", configuration);
        ProjectRuleSet rules = ProjectRuleSet.of(workspace.root());
        new ConversionRun(rules, input).produced(Set.of(OutputFormat.HTML), OutputPlacement.beside());
        Path html = input.value().resolveSibling(input.value().getFileName().toString().replace(".adoc", ".html"));
        return List.of(Files.readString(html), docbook(workspace, input, configuration, rules));
    }

    /*
     * The intermediate the DOCX route reads, rendered from the same sources the HTML was.
     */
    private static String docbook(
        ConvertWorkspace workspace, SafePath input, String configuration, ProjectRuleSet rules
    ) {
        ParsedDocument parsed = new DocumentParse(
            workspace.repository(), input, new ConfiguredLanguage(rules.configuration()).fallback()
        ).parsed();
        return new DocbookText(new SourceDocument(input), exported(workspace, configuration, parsed)).rendered();
    }

    /*
     * The preparation an export runs the citation apparatus through.
     */
    private static ExportTree exported(ConvertWorkspace workspace, String configuration, ParsedDocument parsed) {
        return new ExportTree(
            new CitationTree(new CitationReading(parsed), true), workspace.resources(configuration), parsed
        );
    }
}
