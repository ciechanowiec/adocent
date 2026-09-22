package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Ordinary anchors need no labels, while bibliography labels survive citation conversion.
 */
class ReferenceRenderingTest {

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
            Pattern.compile("<a href=\"#(?:retention|duration|report)\"[^>]*>(.*?)</a>")
                .matcher(rendered(SOURCE)).results().map(match -> match.group(1)).toList()
        );
    }

    @Test
    @SneakyThrows
    void preservesBibliographyLabelsWhenPreparingWordInput(@TempDir Path root) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, SOURCE);
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
        String prepared = new DocxSource(document).prepared();
        assertTrue(prepared.contains("<<report,Retention Report>>"));
        assertTrue(prepared.contains("xref:#duration[the retention period]"));
        assertEquals(rendered(SOURCE), rendered(prepared));
    }

    @Test
    @SneakyThrows
    void rendersSourceCellsAndLiteralTextWithoutPromotingOrdinaryOrDisplayedRecords(@TempDir Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        String html = rendered(Files.readString(workspace.sourceRecord().value()));
        String metadata = Pattern.compile("<div class=\"hdlist source-fields\">(.*?)</table>", Pattern.DOTALL)
            .matcher(html).results().map(match -> match.group(1)).findFirst().orElseThrow();
        List<List<String>> rows = Pattern.compile("<tr>(.*?)</tr>", Pattern.DOTALL).matcher(metadata).results()
            .map(
                row -> Pattern.compile("<td class=\"hdlist[12]\">(.*?)</td>", Pattern.DOTALL)
                    .matcher(row.group()).results().map(cell -> cell.group(1).replaceAll("<[^>]+>", "").strip())
                    .toList()
            )
            .toList();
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
            Pattern.compile("<code>(.*?)</code>").matcher(metadata).results().map(match -> match.group(1)).toList()
        );
        assertEquals(1, Pattern.compile("class=\"hdlist source-fields\"").matcher(html).results().count());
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
