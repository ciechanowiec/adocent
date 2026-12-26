package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.DocbookText;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Ordinary anchors need no labels, while bibliography labels survive citation conversion.
 */
class ReferenceRenderingTest {

    private static final Pattern LINK = Pattern.compile("<a href=\"#(?:retention|duration|report)\"[^>]*>(.*?)</a>");

    private static final Pattern METADATA = Pattern.compile(
        "<div class=\"hdlist source-fields\">(.*?)</table>", Pattern.DOTALL
    );

    private static final Pattern ROW = Pattern.compile("<tr>(.*?)</tr>", Pattern.DOTALL);

    private static final Pattern CELL = Pattern.compile("<td class=\"hdlist[12]\">(.*?)</td>", Pattern.DOTALL);

    private static final Pattern CODE = Pattern.compile("<code>(.*?)</code>");

    private static final Pattern FIELDS = Pattern.compile("class=\"hdlist source-fields\"");

    private static final String SOURCE = """
        = Reference Example

        See the section xref:#retention[] and xref:#duration[the retention period].

        [[retention]]
        == Retention

        [[duration]]The retention period is thirty days.

        Records remain available for thirty days.footnote:period[<<report>>, p. 2: "+Keep records for thirty days.+".]

        [[sources]]
        == Sources

        . [[report,Retention Report]]_Retention Report_
        [horizontal.source-fields]
        Type:: Report
        """;

    @Test
    void rendersSectionTitlesExplicitWordingAndBibliographyLabels() {
        assertEquals(
            List.of("Retention", "the retention period", "Retention Report"),
            LINK.matcher(rendered(SOURCE)).results().map(match -> match.group(1)).toList()
        );
    }

    @ParameterizedTest
    @CsvSource({"',Retention Report', Retention Report", "'', report"})
    @SneakyThrows
    void preservesBibliographyLabelsAndUnlabeledFallbackWhenPreparingWordInput(
        String label, String shown, @TempDir Path root
    ) {
        Path input = root.resolve("document.adoc");
        String source = SOURCE.replace("report,Retention Report", "report" + label);
        Files.writeString(input, source);
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        String docbook = new DocbookText(
            new SourceDocument(repository.required(input)),
            new CitationTree(new CitationReading(document), true)
        ).rendered();
        assertTrue(docbook.contains("<link linkend=\"report\">" + shown + "</link>"), docbook);
        assertTrue(docbook.contains("<link linkend=\"duration\">the retention period</link>"), docbook);
        assertEquals(source, Files.readString(input));
    }

    @Test
    @SneakyThrows
    void rendersSourceCellsAndLiteralTextWithoutPromotingOrdinaryOrDisplayedRecords(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String html = rendered(Files.readString(workspace.sourceRecord().value()));
        String metadata = METADATA.matcher(html).results().map(match -> match.group(1)).findFirst().orElseThrow();
        List<List<String>> rows = ROW.matcher(metadata).results()
            .map(
                row -> CELL.matcher(row.group()).results().map(cell -> cell.group(1).replaceAll("<[^>]+>", "").strip())
                    .toList()
            ).toList();
        assertEquals(
            List.of(
                List.of("Title", "Gate Record Details"), List.of("Type", "Other"),
                List.of("Description", "Paper index of records"), List.of("Status", "unknown"),
                List.of("Archived as", ".adocent/resources/sources/record.txt"),
                List.of("SHA-256", "d60bbe80dfe546f858196df9fd6c6afad3871be37139d61c1c1e67cf2b9c7e87")
            ), rows
        );
        assertEquals(
            List.of(
                ".adocent/resources/sources/record.txt",
                "d60bbe80dfe546f858196df9fd6c6afad3871be37139d61c1c1e67cf2b9c7e87"
            ),
            CODE.matcher(metadata).results().map(match -> match.group(1)).toList()
        );
        assertEquals(1, FIELDS.matcher(html).results().count());
        assertTrue(html.contains("<div class=\"hdlist\">"), html);
        assertTrue(html.contains("Displayed:: `example.txt`"), html);
        assertTrue(html.contains("<p>The adjacent body describes the gate.</p>"), html);
    }

    private static String rendered(String source) {
        return new AsciidoctorEngine().converted(
            source, Options.builder().safe(SafeMode.SECURE).standalone(false).build()
        );
    }
}
