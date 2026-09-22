package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentReading;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.MarkupIndex;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Existing constructors preserve their data without inventing new native assessment.
 */
class DocumentReadingCompatibilityTest {

    @Test
    void retainsFiveArgumentReadingCompatibility(@TempDir Path root) {
        DocumentReading parsed = document(root).reading();
        assertEquals(1, parsed.sourceRecords().orElseThrow().size());
        assertEquals(2, parsed.headings().orElseThrow().size());
        DocumentReading legacy = new DocumentReading(
            parsed.attributes(), parsed.includedFiles(), parsed.diagnostics(), parsed.sourceRecords(), parsed.headings()
        );
        assertEquals(parsed, legacy);
    }

    @Test
    void retainsFourArgumentMarkupCompatibility(@TempDir Path root) {
        MarkupIndex parsed = document(root).markup();
        assertTrue(parsed.structure().isPresent());
        assertEquals(1, parsed.bibliography().size());
        assertEquals(1, parsed.references().size());
        assertEquals(1, parsed.footnotes().size());
        MarkupIndex legacy = new MarkupIndex(
            parsed.anchors(), parsed.references(), parsed.footnotes(), parsed.bibliography()
        );
        assertEquals(parsed.anchors(), legacy.anchors());
        assertEquals(parsed.references(), legacy.references());
        assertEquals(parsed.footnotes(), legacy.footnotes());
        assertEquals(parsed.bibliography(), legacy.bibliography());
        assertTrue(legacy.structure().isEmpty());
    }

    @SneakyThrows
    private static Document document(Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(
            file,
            """
                = Title

                The note cites <<entry>>.footnote:note[A note.]

                [[sources]]
                == Sources

                . [[entry,Entry]]_Entry_
                [horizontal.source-fields]
                Title:: Entry
                """
        );
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), Language.ENGLISH).model();
    }
}
