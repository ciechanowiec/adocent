package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.BlockKind;
import eu.ciechanowiec.adocent.facts.Footnote;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.Reference;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.TableCell;
import eu.ciechanowiec.adocent.facts.Word;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentParseTest {

    private static final Path BOOK = Path.of("book.adoc");

    private static final Path CHAPTER = Path.of("chapter.adoc");

    /* Where in the paragraphs of the fixture the prose of the included file is written. */
    private static final int INCLUDED_PROSE = 12;

    /* How many lines the fixture holds once its one readable include is expanded into it. */
    private static final int EXPANDED_LINES = 54;

    /* A paragraph whose wording begins in one file and is finished by the file that file includes. */
    private static final String STRADDLE = """
        = Straddle

        A paragraph begins in one file
        include::tail.adoc[]
        """;

    private static final String STRADDLE_TAIL = "and ends in the file it includes.\n";

    @Test
    void readsEverySectionWithItsHeadingLevelAndAnchor(@TempDir Path workspace) {
        List<Section> sections = new Fixtures(workspace).book().document().body().sections();
        assertEquals(
            List.of("Introduction", "Included Chapter", "Sources"),
            sections.stream().map(Section::heading).toList()
        );
        assertEquals(List.of(1, 1, 1), sections.stream().map(Section::level).toList());
        assertEquals(
            List.of(Optional.of("intro"), Optional.empty(), Optional.of("sources")),
            sections.stream().map(section -> section.anchor().map(Anchor::id)).toList()
        );
        assertEquals(List.of(), sections.getFirst().subsections());
    }

    @Test
    void placesAHeadingAtTheColumnItsWordingStartsAt(@TempDir Path workspace) {
        Section section = new Fixtures(workspace).book().document().body().sections().getFirst();
        assertEquals(Fixtures.span("book.adoc 5:4-5:15"), section.span());
        assertEquals(5, section.body().size());
    }

    @Test
    void splitsAParagraphIntoTheSentencesItWasWrittenWith(@TempDir Path workspace) {
        Paragraph paragraph = new Fixtures(workspace).book().document().body().paragraphs().getFirst();
        assertEquals(
            "The first sentence of adocent lives here. A second sentence follows it.",
            paragraph.text()
        );
        assertEquals(
            List.of("The first sentence of adocent lives here.", "A second sentence follows it."),
            paragraph.sentences().stream().map(Sentence::text).toList()
        );
        assertEquals(
            List.of(Fixtures.span("book.adoc 7:1-7:41"), Fixtures.span("book.adoc 7:43-7:71")),
            paragraph.sentences().stream().map(Sentence::span).toList()
        );
        assertEquals(
            List.of("The", "first", "sentence", "of", "lives", "here"),
            paragraph.sentences().getFirst().words().stream().map(Word::text).toList()
        );
        assertEquals("The first sentence of lives here.", paragraph.sentences().getFirst().wording());
    }

    @Test
    void readsInlineAdmonitionWordingWithoutTheLabelInFrontOfIt(@TempDir Path workspace) {
        Paragraph paragraph = new Fixtures(workspace).book().document().body().paragraphs().get(1);
        assertEquals("An inline admonition carries wording too.", paragraph.text());
        assertEquals(Fixtures.span("book.adoc 9:7-9:47"), paragraph.span());
    }

    @Test
    void namesTheListItemThatAParagraphIsWrittenIn(@TempDir Path workspace) {
        List<Paragraph> paragraphs = new Fixtures(workspace).book().document().body().paragraphs();
        Paragraph continuation = paragraphs.get(4);
        assertEquals("A continuation paragraph belongs to the second item.", continuation.text());
        assertEquals(Optional.of("*"), continuation.listItem().map(ListItem::marker));
        assertEquals(List.of(), continuation.listItem().orElseThrow().siblings());
        assertEquals(List.of(), continuation.listItem().orElseThrow().continuations());
    }

    @Test
    void readsListItemsWithTheirMarkersSiblingsAndContinuations(@TempDir Path workspace) {
        List<ListItem> items = new Fixtures(workspace).book().document().body().listItems();
        assertEquals(List.of("*", "*", "."), items.stream().map(ListItem::marker).toList());
        assertEquals(List.of(1, 1, 1), items.stream().map(ListItem::depth).toList());
        assertEquals(List.of(1, 1, 0), items.stream().map(item -> item.siblings().size()).toList());
        assertEquals(
            Optional.of("second item"), items.get(1).header().map(Paragraph::text)
        );
        assertEquals(
            List.of("A continuation paragraph belongs to the second item."),
            items.get(1).continuations().stream().map(Paragraph::text).toList()
        );
        assertEquals(Fixtures.span("book.adoc 12:1-12:13"), items.get(1).span());
        assertEquals(Fixtures.span("book.adoc 12:3-12:13"), items.get(1).header().orElseThrow().span());
    }

    @Test
    void readsListingAndLiteralBlocksWithTheLinesInsideThem(@TempDir Path workspace) {
        List<Block> blocks = new Fixtures(workspace).book().document().body().blocks();
        assertEquals(List.of(BlockKind.LISTING, BlockKind.LITERAL), blocks.stream().map(Block::kind).toList());
        assertEquals(Optional.of("java"), blocks.getFirst().languageTag());
        assertEquals(List.of("int answer = 42;"), blocks.getFirst().lines());
        assertEquals(Fixtures.span("book.adoc 18:1-18:16"), blocks.getFirst().span());
        assertEquals(List.of("+---+", "| A |", "+---+"), blocks.get(1).lines());
        assertEquals(Fixtures.span("book.adoc 22:1-24:5"), blocks.get(1).span());
    }

    @Test
    void doesNotAssertAnIsolatedLiteralBoxIsADiagram(@TempDir Path workspace) {
        List<Block> diagrams = new Fixtures(workspace).book().facts().diagrams();
        assertEquals(List.of(), diagrams);
    }

    @Test
    void readsTableCellsWithTheirRowColumnAndHeaderFlag(@TempDir Path workspace) {
        List<TableCell> cells = new Fixtures(workspace).book().document().body().cells();
        assertEquals(List.of("Head A", "Head B", "Body A", "Body B"), cells.stream().map(TableCell::text).toList());
        assertEquals(List.of(1, 1, 2, 2), cells.stream().map(TableCell::row).toList());
        assertEquals(List.of(1, 2, 1, 2), cells.stream().map(TableCell::column).toList());
        assertEquals(List.of(true, true, false, false), cells.stream().map(TableCell::header).toList());
        assertEquals(Fixtures.span("book.adoc 28:10-28:15"), cells.get(1).span());
    }

    @Test
    void resolvesEveryReferenceAgainstTheAnchorsTheDocumentDeclares(@TempDir Path workspace) {
        ParsedDocument document = new Fixtures(workspace).book();
        assertEquals(
            List.of("intro", "sources", "web-source"),
            document.document().markup().anchors().stream().map(Anchor::id).toList()
        );
        assertEquals(
            Optional.of("Example Source"), document.document().markup().anchors().get(2).referenceText()
        );
        assertEquals(
            List.of("intro", "missing", "web-source"),
            document.document().markup().references().stream().map(Reference::target).toList()
        );
        assertEquals(
            List.of(true, false, true),
            document.document().markup().references().stream().map(Reference::resolved).toList()
        );
        assertEquals(Fixtures.span("book.adoc 34:19-34:29"), document.document().markup().references().get(1).span());
    }

    @Test
    void readsAFootnoteWithTheBibliographyEntriesItCites(@TempDir Path workspace) {
        Footnote footnote = new Fixtures(workspace).book().document().markup().footnotes().getFirst();
        assertEquals(Optional.of("one"), footnote.id());
        assertEquals(List.of("web-source"), footnote.citations());
        assertEquals(
            Optional.of("<<web-source>>, p. 12: \"+exact wording+\"."), footnote.body()
        );
        assertFalse(footnote.reuse());
    }

    @Test
    void readsTheReuseFormOfAFootnoteAsCarryingNoBodyOfItsOwn(@TempDir Path workspace) {
        List<Footnote> footnotes = new Fixtures(workspace).book().document().markup().footnotes();
        assertEquals(2, footnotes.size());
        assertEquals(List.of(false, true), footnotes.stream().map(Footnote::reuse).toList());
        assertEquals(Optional.empty(), footnotes.get(1).body());
        assertEquals(List.of(), footnotes.get(1).citations());
    }

    @Test
    void classifiesABibliographyEntryFromTheFieldsItCarries(@TempDir Path workspace) {
        BibliographyEntry entry = new Fixtures(workspace).book().document().markup().bibliography().getFirst();
        assertEquals("web-source", entry.anchor().id());
        assertEquals("Example Source", entry.label());
        assertEquals(SourceClass.WEB_SOURCE, entry.sourceClass());
        assertEquals(Optional.of("Web page"), entry.type());
        assertEquals(Optional.of("Live"), entry.status());
        assertEquals(
            List.of("Type", "URL", "Accessed", "Status"), List.copyOf(entry.fields().keySet())
        );
        assertEquals("https://example.com/page", entry.fields().get("URL"));
    }

    @Test
    void substitutesAttributesBeforeTheModelIsBuilt(@TempDir Path workspace) {
        ParsedDocument document = new Fixtures(workspace).book();
        assertEquals("adocent", document.document().reading().attributes().get("owner"));
        assertTrue(document.document().body().paragraphs().getFirst().text().contains("of adocent lives"));
    }

    @Test
    void reportsWordingOfAnIncludedFileByThatFilesOwnPath(@TempDir Path workspace) {
        ParsedDocument document = new Fixtures(workspace).book();
        assertEquals(List.of(CHAPTER), document.document().reading().includedFiles());
        assertEquals(Fixtures.span("chapter.adoc 1:4-1:19"), document.document().body().sections().get(1).span());
        Paragraph inside = document.document().body().paragraphs().get(INCLUDED_PROSE);
        assertEquals("A sentence written in the included file.", inside.text());
        assertEquals(Fixtures.span("chapter.adoc 3:1-3:40"), inside.span());
    }

    @Test
    void reportsAMissingIncludedFileAsOneDiagnostic(@TempDir Path workspace) {
        List<RenderDiagnostic> complaints = new Fixtures(workspace).book().document().reading().diagnostics();
        assertEquals(1, complaints.size());
        assertEquals(Severity.ERROR, complaints.getFirst().severity());
        assertEquals(
            "The included file absent.adoc names no readable file", complaints.getFirst().message()
        );
        assertEquals(Fixtures.span("book.adoc 43:1-43:22"), complaints.getFirst().where());
    }

    @Test
    void namesTheInputAndSpansTheWholeOfTheExpandedSources(@TempDir Path workspace) {
        ParsedDocument document = new Fixtures(workspace).book();
        assertEquals(BOOK, document.document().input());
        assertEquals(Language.ENGLISH, document.document().language());
        assertEquals(Fixtures.span("book.adoc 1:1-53:13"), document.document().span());
        assertEquals(EXPANDED_LINES, document.document().source().count());
    }

    /*
     * A span names one file, so the one the straddling paragraph is given ends where the file it began
     * in ends rather than carrying the line number the included file finished it on. The wording is
     * still read whole, because what the document says and where it was written are two questions.
     */
    @Test
    void endsAParagraphSpanWhereTheFileItBeginsInEnds(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        fixtures.written("tail.adoc", STRADDLE_TAIL);
        ParsedDocument document = fixtures.parsed("straddle.adoc", STRADDLE, Language.ENGLISH);
        Paragraph paragraph = document.document().body().paragraphs().getFirst();
        assertEquals(
            "A paragraph begins in one file and ends in the file it includes.", paragraph.text()
        );
        assertEquals(Fixtures.span("straddle.adoc 3:1-3:30"), paragraph.span());
        assertEquals(Fixtures.span("straddle.adoc 1:1-3:30"), document.document().span());
    }

    @Test
    void readsAFileNamedForPolishAsPolishAndAnyOtherFileAsTheDefaultLanguage(@TempDir Path workspace) {
        Fixtures fixtures = new Fixtures(workspace);
        assertEquals(
            Language.POLISH, fixtures.parsed("translated.pl.adoc", "A line.\n", Language.ENGLISH).document().language()
        );
        assertEquals(
            Language.POLISH, fixtures.parsed("plain.adoc", "A line.\n", Language.POLISH).document().language()
        );
    }

    @Test
    void readsTheDocumentAsOnlyTheWordingItsAuthorWroteForAReader(@TempDir Path workspace) {
        String wording = new AuthorWording(new Fixtures(workspace).book().document().source()).text();
        assertTrue(wording.contains("The first sentence of"));
        assertFalse(wording.contains("A comment line nobody reads"));
        assertFalse(wording.contains("mvn clean package"));
    }
}
