package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SourceExpansionTest {

    private static final String BOOK = "book.adoc";

    private static final String DEEP = "deep.adoc";

    @Test
    void expandsANestedIncludeKeepingEveryLineAtItsOwnFile(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        Path deepest = Path.of(DEEP);
        fixtures.written(DEEP, "the deepest line\n");
        fixtures.written("chapter.adoc", "include::deep.adoc[]\n");
        Document document = fixtures.parsed(BOOK, "include::chapter.adoc[]\n", Language.ENGLISH);
        assertEquals(List.of(Path.of("chapter.adoc"), deepest), document.reading().includedFiles());
        assertEquals(1, document.source().count());
        assertEquals(deepest, document.source().at(1).path());
        assertEquals("the deepest line", document.source().at(1).text());
    }

    @Test
    void refusesAnIncludeThatLeavesTheProjectRepository(@TempDir Path workspace) {
        Path nested = workspace.resolve("docs");
        Fixtures fixtures = new Fixtures(nested);
        Path input = fixtures.written(BOOK, "include::../outside.adoc[]\n");
        ProjectRepository repository = new ProjectRepository(nested);
        List<RenderDiagnostic> complaints = new DocumentParse(repository, repository.required(input), Language.ENGLISH)
            .model().reading().diagnostics();
        assertEquals(1, complaints.size());
        assertEquals(
            "The included file ../outside.adoc leaves the project repository",
            complaints.getFirst().message()
        );
    }

    @Test
    void refusesAnIncludeThatNamesTheFileIncludingIt(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written("chapter.adoc", "include::book.adoc[]\n");
        Document document = fixtures.parsed(BOOK, "include::chapter.adoc[]\n", Language.ENGLISH);
        assertEquals(1, document.reading().diagnostics().size());
        assertEquals(
            "The included file book.adoc is included by the file it includes",
            document.reading().diagnostics().getFirst().message()
        );
    }

    @Test
    void reportsARefusalWhereTheDirectiveWasWritten(@TempDir Path workspace) {
        Document document = new Fixtures(workspace).parsed(
            BOOK, "= Title\n\ninclude::absent.adoc[leveloffset=+1]\n", Language.ENGLISH
        );
        assertEquals(
            Fixtures.span("book.adoc 3:1-3:36"), document.reading().diagnostics().getFirst().where()
        );
        assertTrue(document.reading().includedFiles().isEmpty());
    }
}
