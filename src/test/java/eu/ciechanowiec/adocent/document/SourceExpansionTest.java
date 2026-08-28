package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SourceExpansionTest {

    private static final String BOOK = "book.adoc";

    private static final String DEEP = "deep.adoc";

    private static final String CHAPTER = "chapter.adoc";

    private static final String REGIONS = """
        before the region
        // tag::wanted[]
        inside the region
        // end::wanted[]
        after the region
        """;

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

    @Test
    void takesOnlyTheLinesTheTagNames(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        Document document = fixtures.parsed(BOOK, "include::chapter.adoc[tag=wanted]\n", Language.ENGLISH);
        assertEquals(1, document.source().count());
        assertEquals(Path.of(CHAPTER), document.source().at(1).path());
        assertEquals(3, document.source().at(1).number());
        assertEquals("inside the region", document.source().at(1).text());
    }

    /*
     * The numbers the lines keep are the numbers they were written at, not the numbers they landed on
     * once the selection took the rest away. That is the whole point of selecting rather than
     * trimming: a finding in a selected line names the place an author can open and read.
     */
    @Test
    void takesOnlyTheLinesTheRangeNamesAndKeepsTheirOwnNumbers(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        Document document = fixtures.parsed(BOOK, "include::chapter.adoc[lines=3..-1]\n", Language.ENGLISH);
        assertEquals(3, document.source().count());
        assertEquals(
            List.of(3, 4, 5),
            IntStream.rangeClosed(1, 3).mapToObj(document.source()::at).map(SourceLine::number).toList()
        );
    }

    @Test
    void refusesADirectiveCarryingAnAttributeItCannotHonour(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        Document document = fixtures.parsed(BOOK, "include::chapter.adoc[bogus=1]\n", Language.ENGLISH);
        assertEquals(
            "The included file chapter.adoc is asked for with the unsupported include attribute bogus",
            document.reading().diagnostics().getFirst().message()
        );
        assertEquals(0, document.source().count());
    }

    /*
     * A wildcard selects by a rule rather than by a name. Reading it as a name would take the lines of
     * a tag literally called "*", which is no tag at all, so the whole file would arrive under a
     * directive that asked for part of it.
     */
    @Test
    void refusesATagSelectorItCannotHonour(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        Document document = fixtures.parsed(BOOK, "include::chapter.adoc[tags=*]\n", Language.ENGLISH);
        assertEquals(
            "The included file chapter.adoc is asked for with the unsupported include tag *",
            document.reading().diagnostics().getFirst().message()
        );
        assertEquals(0, document.source().count());
    }
}
