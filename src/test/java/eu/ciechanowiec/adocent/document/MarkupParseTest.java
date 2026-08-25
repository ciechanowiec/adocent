package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MarkupParseTest {

    @Test
    void reportsAnAsciidoctorComplaintAsOneDiagnostic(@TempDir Path workspace) {
        List<RenderDiagnostic> complaints = new Fixtures(workspace).parsed(
            "book.adoc",
            """
                = Title

                |===
                |an unclosed table
                """,
            Language.ENGLISH
        ).reading().diagnostics();
        assertEquals(1, complaints.size());
        assertTrue(complaints.getFirst().message().contains("table"));
        assertEquals(Path.of("book.adoc"), complaints.getFirst().where().path());
    }

    @Test
    void reportsNoDiagnosticForADocumentAsciidoctorAccepts(@TempDir Path workspace) {
        Document document = new Fixtures(workspace).parsed(
            "book.adoc", "= Title\n\nA plain paragraph.\n", Language.ENGLISH
        );
        assertEquals(List.of(), document.reading().diagnostics());
    }

    @Test
    void readsTheAttributesTheDocumentDeclares(@TempDir Path workspace) {
        Document document = new Fixtures(workspace).parsed(
            "book.adoc", "= Title\n:owner: adocent\n:year: 2026\n\nA paragraph.\n", Language.ENGLISH
        );
        assertEquals("adocent", document.reading().attributes().get("owner"));
        assertEquals("2026", document.reading().attributes().get("year"));
    }
}
