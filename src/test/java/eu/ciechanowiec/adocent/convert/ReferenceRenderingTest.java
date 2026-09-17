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

    private static String rendered(String source) {
        return new AsciidoctorEngine().converted(
            source, Options.builder().safe(SafeMode.SECURE).standalone(false).build()
        );
    }
}
