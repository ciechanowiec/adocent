package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Reference;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Wrapped source items retain literal text and the original locations of included occurrences.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ProtectedCitationTest {

    private static final int MARKER_COLUMN = 18;

    private static final int QUOTE_COLUMN = 22;

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record.v1,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    private static final String WRAPPED = """
        The gate is open.footnote:record[<<record.v1>>, p. 1: "+The `gate` is
        open; <<literal>> and the path C:\\notes ends [here\\].+";
        <<record.v1>>, p. 2: "+The second passage.+".]
        """;

    private final Language language;

    ProtectedCitationTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void retainsProtectedPayloadsAndRepeatedSourceItemsAcrossIncludes(@TempDir Path root) {
        Files.writeString(root.resolve("claim.adoc"), WRAPPED);
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            "= Notes\n\ninclude::claim.adoc[]\n" + SOURCES
        );
        CitedFootnote citation = new CitationReading(document).citations().getFirst();
        assertEquals(
            List.of("The `gate` is\nopen; <<literal>> and the path C:\\notes ends [here\\].", "The second passage."),
            citation.items().stream().map(item -> item.quote().orElseThrow()).toList()
        );
        assertEquals(
            List.of("record.v1", "record.v1"), citation.items().stream()
                .map(item -> item.reference().orElseThrow()).toList()
        );
        assertEquals(
            List.of("record.v1", "record.v1"), document.document().markup().references().stream()
                .map(Reference::target).toList()
        );
        Path included = Path.of("claim.adoc");
        assertEquals(
            new SourceSpan(included, 1, MARKER_COLUMN, 1, MARKER_COLUMN), citation.found("marker").span()
        );
        CitedItem second = citation.items().getLast();
        assertEquals(
            new SourceSpan(included, 3, 1, 3, 1), citation.found("item", second.offset(), 1).span()
        );
        assertEquals(List.of(), new FootnoteFormat().findings(document));
    }

    @Test
    @SneakyThrows
    void reportsAChangedWrappedQuoteAtItsIncludedPositionAndRestoresIt(@TempDir Path root) {
        Path included = root.resolve("claim.adoc");
        Files.writeString(included, WRAPPED);
        String source = "= Notes\n\ninclude::claim.adoc[]\n" + SOURCES;
        CitationWorkspace workspace = new CitationWorkspace(root, this.language);
        assertEquals(List.of(), new QuoteDelimiters().findings(workspace.parsed(source)));
        Files.writeString(included, WRAPPED.replace("\"+The second passage.+\"", "\"The second passage.\""));
        List<Finding> found = new QuoteDelimiters().findings(workspace.parsed(source));
        assertEquals(1, found.size());
        assertEquals(Path.of("claim.adoc"), found.getFirst().span().path());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(QUOTE_COLUMN, found.getFirst().span().startColumn());
        Files.writeString(included, WRAPPED);
        assertEquals(List.of(), new QuoteDelimiters().findings(workspace.parsed(source)));
    }

    @Test
    void classifiesResolvedOrdinaryReferencesAfterTheOptionalInferencePrefix(@TempDir Path root) {
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            """
                = Notes

                [[ordinary]]An ordinary paragraph.

                A note.footnote:[<<ordinary>>?]
                A note.footnote:[Inferred from: <<ordinary>>!]
                A note.footnote:[Inferred from: <<missing>>?]
                A claim.footnote:[Inferred from: <<record.v1>>, p. 1: "+Open.+".]
                """ + SOURCES
        );
        List<CitedFootnote> footnotes = new CitationReading(document).footnotes();
        assertEquals(List.of(false, false, false, true), footnotes.stream().map(CitedFootnote::citation).toList());
        assertEquals(
            List.of("missing"), document.document().markup().references().stream()
                .filter(reference -> !reference.resolved()).map(Reference::target).toList()
        );
        assertFalse(footnotes.getLast().direct());
    }

    @Test
    void keepsCodePunctuationOutOfClaimBoundariesAndDoesNotHideLaterParagraphs(@TempDir Path root) {
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            """
                = Notes

                An unmatched `tick.

                All hosts use `config. value`.footnote:[<<record.v1>>, p. 1: "+Hosts use a setting.+".]

                Another unmatched `tick.
                """.replace(
                "All hosts use", this.language == Language.ENGLISH ? "All hosts use" : "Wszystkie hosty używają"
            ) + SOURCES
        );
        List<CitedFootnote> citations = new CitationReading(document).citations();
        assertEquals(1, citations.size());
        assertTrue(
            citations.getFirst().claim().startsWith(
                this.language == Language.ENGLISH ? "All hosts use " : "Wszystkie hosty używają "
            )
        );
        assertEquals(1, new InferencePrefix().findings(document).size());
    }

    @Test
    void doesNotDiscoverMacrosInsideCodeOrJoinUnrelatedParagraphs(@TempDir Path root) {
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            """
                = Notes

                `footnote:code[<<record.v1>>: "+Ignored.+".]`

                A claim.footnote:unfinished[<<record.v1>>: "+Unclosed.

                Another paragraph with a bracket.]

                A claim.footnote:invalid.name[<<record.v1>>: "+Not a native name.+".]
                """ + SOURCES
        );
        assertTrue(new CitationReading(document).footnotes().isEmpty());
        assertTrue(new AuthorWording(document).text().contains("Another paragraph with a bracket.]"));
    }

    @Test
    void preservesEscapedAndDisplayedMacroTextAndRejectsExcludedClosers(@TempDir Path root) {
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            """
                = Notes

                A literal \\footnote:escaped[<<record.v1>>, p. 1: "+Ignored.+".]

                A literal +footnote:protected[<<record.v1>>, p. 1.]+ example.

                An unfinished footnote:broken[Text
                ----
                Only this displayed line closes it.]
                ----
                """ + SOURCES
        );
        assertTrue(new CitationReading(document).footnotes().isEmpty());
        assertTrue(new AuthorWording(document).text().contains("An unfinished footnote:broken[Text"));
    }

    @Test
    void preservesRealReferencesAndCitationsAfterWhitespaceOnlyBlankLines(@TempDir Path root) {
        String text = "= Notes\n\nA dangling +sign.\n  \n"
            + "A claim.footnote:[<<record.v1>>, p. 1: \"+Open.+\".]\n\n"
            + "A closing +sign and <<missing>>.\n" + SOURCES;
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(text);
        assertEquals(1, new CitationReading(document).citations().size());
        assertTrue(
            document.document().markup().references().stream().anyMatch(
                reference -> "missing".equals(reference.target())
            )
        );
    }

    @Test
    @SneakyThrows
    void joinsAdjacentMarkersAcrossIncludesInExpandedOrder(@TempDir Path root) {
        Files.writeString(root.resolve("first.adoc"), "All hosts.footnote:[<<record.v1>>, p. 1: \"+Hosts.+\".]\n");
        Files.writeString(
            root.resolve("second.adoc"), "footnote:[Inferred from: <<record.v1>>, p. 1: \"+Hosts.+\".]\n"
        );
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            "= Notes\n\ninclude::first.adoc[]\ninclude::second.adoc[]\n" + SOURCES
        );
        List<CitedFootnote> footnotes = new CitationReading(document).footnotes();
        assertEquals(2, footnotes.size());
        assertEquals(2, ClaimSegment.in(footnotes).getFirst().footnotes().size());
        assertEquals(0, new InferencePrefix().findings(document).size());
        assertEquals(1, new FootnoteFormat().findings(document).size());
    }
}
