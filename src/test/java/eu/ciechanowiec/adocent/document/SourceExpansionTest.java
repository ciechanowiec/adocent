package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class SourceExpansionTest {

    private static final String BOOK = "book.adoc";

    private static final String DEEP = "deep.adoc";

    private static final String CHAPTER = "chapter.adoc";

    private static final String BYTE_ORDER_MARK = Character.toString(0xFEFF);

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
        ParsedDocument document = fixtures.parsed(BOOK, "include::chapter.adoc[]\n", Language.ENGLISH);
        assertEquals(List.of(Path.of("chapter.adoc"), deepest), document.document().reading().includedFiles());
        assertEquals(1, document.document().source().count());
        assertEquals(deepest, document.document().source().at(1).path());
        assertEquals("the deepest line", document.document().source().at(1).text());
    }

    /*
     * A byte order mark opening an included file is taken off, as Asciidoctor takes it off, so a heading
     * opening the file stays a heading. Left in place, the mark would stand before the equals signs and
     * turn the heading into a line of a paragraph.
     */
    @ParameterizedTest
    @CsvSource({"ENGLISH, Chapter, The chapter holds the details.", "POLISH, Rozdział, Rozdział zawiera szczegóły."})
    void readsAHeadingOpeningAnIncludedFileAfterItsByteOrderMark(
        Language language, String title, String text, @TempDir Path workspace
    ) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, "%s== %s%n%n%s%n".formatted(BYTE_ORDER_MARK, title, text));
        ParsedDocument document = fixtures.parsed(BOOK, "= Title\n\ninclude::chapter.adoc[]\n", language);
        assertEquals("== " + title, document.document().source().at(3).text());
        assertEquals(
            List.of("Title", title),
            document.facts().headings().stream().map(ParsedHeading::rendered).toList()
        );
    }

    @Test
    void refusesAnIncludeThatLeavesTheProjectRepository(@TempDir Path workspace) {
        Path nested = workspace.resolve("docs");
        Fixtures fixtures = new Fixtures(nested);
        Path input = fixtures.written(BOOK, "include::../outside.adoc[]\n");
        ProjectRepository repository = new ProjectRepository(nested);
        List<RenderDiagnostic> complaints = new DocumentParse(repository, repository.required(input), Language.ENGLISH)
            .parsed().document().reading().diagnostics();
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
        ParsedDocument document = fixtures.parsed(BOOK, "include::chapter.adoc[]\n", Language.ENGLISH);
        assertEquals(1, document.document().reading().diagnostics().size());
        assertEquals(
            "The included file book.adoc is included by the file it includes",
            document.document().reading().diagnostics().getFirst().message()
        );
    }

    @Test
    void reportsARefusalWhereTheDirectiveWasWritten(@TempDir Path workspace) {
        ParsedDocument document = new Fixtures(workspace).parsed(
            BOOK, "= Title\n\ninclude::absent.adoc[leveloffset=+1]\n", Language.ENGLISH
        );
        assertEquals(
            Fixtures.span("book.adoc 3:1-3:36"), document.document().reading().diagnostics().getFirst().where()
        );
        assertTrue(document.document().reading().includedFiles().isEmpty());
    }

    /*
     * A directive asking for a level offset is expanded as Asciidoctor expands it: the offset is set
     * before the taken lines and the offset in force before the directive is restored after them,
     * each entry kept apart from the taken lines by a blank line and placed where the directive was
     * written. Where no offset was in force, the attribute is unset again.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            '' | +1 | :leveloffset!:
            '' | 2 | :leveloffset!:
            ':leveloffset: 1' | +1 | :leveloffset: 1
            ':leveloffset: 2' | -1 | :leveloffset: 2
            ':leveloffset: +1' | 1 | :leveloffset: 1
            """
    )
    void setsTheAskedOffsetAroundTheTakenLinesAndRestoresTheOneBefore(
        String before, String asked, String restored, @TempDir Path workspace
    ) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, "= Chapter\n");
        ParsedDocument document = fixtures.parsed(
            BOOK, "%s%ninclude::chapter.adoc[leveloffset=%s]%n".formatted(before, asked), Language.ENGLISH
        );
        List<SourceLine> lines = document.document().source().lines();
        assertEquals(
            List.of(before, ":leveloffset: " + asked, "", "= Chapter", "", restored),
            lines.stream().map(SourceLine::text).toList()
        );
        assertEquals(
            List.of(1, 2, 2, 1, 2, 2), lines.stream().map(SourceLine::number).toList()
        );
    }

    /*
     * An offset asked for by a directive in an included file is set and restored inside the lines the
     * outer directive took, so the inner chapter is shifted by both offsets and the outer offset is in
     * force again once the inner chapter ends.
     */
    @Test
    void nestsTheOffsetOfADirectiveInAnIncludedFile(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(DEEP, "= Deep\n");
        fixtures.written(CHAPTER, "= Chapter\n\ninclude::deep.adoc[leveloffset=+1]\n");
        ParsedDocument document = fixtures.parsed(
            BOOK, "= Book\n\ninclude::chapter.adoc[leveloffset=+1]\n", Language.ENGLISH
        );
        assertEquals(
            List.of(
                "= Book", "", ":leveloffset: +1", "", "= Chapter", "", ":leveloffset: +1", "", "= Deep", "",
                ":leveloffset: 1", "", ":leveloffset!:"
            ),
            document.document().source().lines().stream().map(SourceLine::text).toList()
        );
        assertEquals(List.of(), document.document().reading().diagnostics());
    }

    @Test
    void takesOnlyTheLinesTheTagNames(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        ParsedDocument document = fixtures.parsed(BOOK, "include::chapter.adoc[tag=wanted]\n", Language.ENGLISH);
        assertEquals(1, document.document().source().count());
        assertEquals(Path.of(CHAPTER), document.document().source().at(1).path());
        assertEquals(3, document.document().source().at(1).number());
        assertEquals("inside the region", document.document().source().at(1).text());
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
        ParsedDocument document = fixtures.parsed(BOOK, "include::chapter.adoc[lines=3..-1]\n", Language.ENGLISH);
        assertEquals(3, document.document().source().count());
        assertEquals(
            List.of(3, 4, 5),
            IntStream.rangeClosed(1, 3).mapToObj(document.document().source()::at).map(SourceLine::number).toList()
        );
    }

    @Test
    void refusesADirectiveCarryingAnAttributeItCannotHonour(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        ParsedDocument document = fixtures.parsed(BOOK, "include::chapter.adoc[bogus=1]\n", Language.ENGLISH);
        assertEquals(
            "The included file chapter.adoc is asked for with the unsupported include attribute bogus",
            document.document().reading().diagnostics().getFirst().message()
        );
        assertEquals(0, document.document().source().count());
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
        ParsedDocument document = fixtures.parsed(BOOK, "include::chapter.adoc[tags=*]\n", Language.ENGLISH);
        assertEquals(
            "The included file chapter.adoc is asked for with the unsupported include tag *",
            document.document().reading().diagnostics().getFirst().message()
        );
        assertEquals(0, document.document().source().count());
    }

    /*
     * A tag the directive names and the file does not declare is complained about where the directive
     * was written, at the warning severity Asciidoctor raises it at, whatever language the document is
     * read in. The empty selection still arrives, so nothing else about the document changes.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void complainsAboutAnUndeclaredTagAtTheDirective(Language language, @TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        ParsedDocument document = fixtures.parsed(BOOK, "= Title\n\ninclude::chapter.adoc[tag=Wanted]\n", language);
        assertEquals(
            List.of(
                new RenderDiagnostic(
                    Severity.WARNING,
                    "The included file chapter.adoc declares no tag 'Wanted'",
                    Fixtures.span("book.adoc 3:1-3:33")
                )
            ),
            document.document().reading().diagnostics()
        );
        assertEquals(
            List.of(Path.of(BOOK)), document.document().source().lines().stream().map(SourceLine::path).distinct()
                .toList()
        );
    }

    /*
     * Every occurrence of a directive is read on its own, and a directive written in an included file
     * is complained about in that file, at the line it was written on.
     */
    @Test
    void complainsAboutEachOccurrenceInTheFileThatWroteTheDirective(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(DEEP, "// tag::kept[]\nkept line\n");
        fixtures.written(CHAPTER, "intro\ninclude::deep.adoc[tag=kept]\n");
        ParsedDocument document = fixtures.parsed(
            BOOK, "include::chapter.adoc[]\n\ninclude::chapter.adoc[]\n", Language.ENGLISH
        );
        String unclosed = "The included file deep.adoc leaves the tag 'kept' opened at line 1 unclosed";
        assertEquals(
            List.of(unclosed, unclosed),
            document.document().reading().diagnostics().stream().map(RenderDiagnostic::message).toList()
        );
        assertEquals(
            List.of(Fixtures.span("chapter.adoc 2:1-2:28"), Fixtures.span("chapter.adoc 2:1-2:28")),
            document.document().reading().diagnostics().stream().map(RenderDiagnostic::where).toList()
        );
        assertEquals(
            2, document.document().source().lines().stream().filter(line -> "kept line".equals(line.text())).count()
        );
    }

    /*
     * A tag name written with an attribute reference is refused as unsupported, as it was before tags
     * were compared, and no complaint about a missing tag is made up from the unreplaced reference.
     */
    @Test
    void refusesATagNameHoldingAnAttributeReferenceWithoutClaimingItMissing(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        ParsedDocument document = fixtures.parsed(
            BOOK, "= Title\n:t: wanted\n\ninclude::chapter.adoc[tag={t}]\n", Language.ENGLISH
        );
        assertEquals(
            List.of("The included file chapter.adoc is asked for with the unsupported include tag {t}"),
            document.document().reading().diagnostics().stream().map(RenderDiagnostic::message).toList()
        );
    }

    /*
     * A directive Asciidoctor never reaches raises no complaint about its tags, whether a comment block
     * or a conditional that does not hold keeps it from the parse.
     */
    @ParameterizedTest
    @ValueSource(strings = {"////\n%s\n////\n", "ifdef::nothing[]\n%s\nendif::[]\n"})
    void complainsAboutNoDirectiveTheParseDoesNotReach(String around, @TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written(CHAPTER, REGIONS);
        ParsedDocument document = fixtures.parsed(
            BOOK, "= Title\n\n" + around.formatted("include::chapter.adoc[tag=Wanted]"), Language.ENGLISH
        );
        assertEquals(List.of(), document.document().reading().diagnostics());
    }
}
