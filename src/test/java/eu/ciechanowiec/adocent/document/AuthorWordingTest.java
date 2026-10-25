package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AuthorWordingTest {

    private static final String KEPT = "The author wrote this";

    @ParameterizedTest
    @ValueSource(strings = {"[[sources]", "[[sources", "[[źródła]"})
    void keepsAnUnclosedStandaloneIdentifierOutOfWording(String anchor, @TempDir Path root) {
        DocumentSource source = new DocumentSource(List.of(new SourceLine(root.resolve("notes.adoc"), 1, anchor)));
        assertTrue(new AuthorWording(source).text().isBlank());
        assertTrue(new AuthorWording(source).excluded().contains(1));
    }

    @Test
    void retainsProseAndCitationOpenersOnALineStartingWithAnInlineAnchor(@TempDir Path root) {
        DocumentSource source = new DocumentSource(
            List.of(
                new SourceLine(root.resolve("notes.adoc"), 1, "[[here]]Authored; text.footnote:[An ordinary note.]")
            )
        );
        AuthorWording author = new AuthorWording(source);
        assertFalse(author.excluded().contains(1));
        assertTrue(author.text().contains("Authored; text."));
        assertEquals(1, FootnoteMarkup.in(source, author.excluded()).size());
    }

    @Test
    void masksIncludedFieldsWhileKeepingRootProseAtTheirLocalNumbers(@TempDir Path root) {
        DocumentSource source = sourcesWithIncludedFields(root);
        DocumentSource masked = new AuthorWording(source).masked();
        assertEquals(source.count(), masked.count());
        assertEquals("Root line two.", masked.at(2).text());
        assertEquals("Root line three.", masked.at(3).text());
        assertEquals(
            source.lines().stream().map(SourceLine::span).toList(),
            masked.lines().stream().map(SourceLine::span).toList()
        );
        assertTrue(
            masked.lines().stream().filter(line -> line.path().equals(Path.of("fields.adoc")))
                .allMatch(line -> line.text().isBlank())
        );
        assertFalse(new AuthorWording(source).excluded().contains(2));
        assertFalse(new AuthorWording(source).excluded().contains(3));
    }

    @Test
    void dropsALineCommentAndTheBlockOfCommentedLines(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                // a remark nobody reads
                ////
                a commented paragraph
                ////
                %s.
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("remark"));
        assertFalse(wording.contains("commented paragraph"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsAnAttributeEntryAndEveryReferenceToOne(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                :owner: Ministry of Silly Walks
                :!draft:

                %s about {owner}.
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("Ministry"));
        assertFalse(wording.contains("owner"));
        assertFalse(wording.contains("draft"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsAUrlAndTheMacrosWrittenAroundIt(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                %s at https://example.com/deep/page and image:diagram.png[a caption].

                Write to mailto:nobody@example.com and see link:other.adoc[elsewhere].
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("example.com"));
        assertFalse(wording.contains("diagram.png"));
        assertFalse(wording.contains("caption"));
        assertFalse(wording.contains("other.adoc"));
        assertTrue(wording.contains("elsewhere"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsAMonospacedSpanAndAPassthroughSpan(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            "%s about `mvn clean package` and +literal text+ alike.%n".formatted(KEPT)
        );
        assertFalse(wording.contains("mvn clean package"));
        assertFalse(wording.contains("literal text"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsAListingBlockAndALiteralBlock(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                [source,java]
                ----
                int misspelledd = 42;
                ----

                ....
                asciiart drawinng
                ....

                %s.
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("misspelledd"));
        assertFalse(wording.contains("drawinng"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsEveryLineOfABibliographyEntry(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                %s.

                [[sources]]
                == Sources

                . [[web-source,Example Source]]_Beispiel Quelle_
                [horizontal.source-fields]
                Type:: Web page
                URL:: https://example.com/page
                Accessed:: 2026-08-25
                Status:: Live
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("Beispiel"));
        assertFalse(wording.contains("Web page"));
        assertFalse(wording.contains("Accessed"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsACitationLocatorAndTheQuotedWordingInsideIt(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            "%s.footnote:one[<<web-source>>, p. 12: \"+ipsissima verba+\".]%n".formatted(KEPT)
        );
        assertFalse(wording.contains("web-source"));
        assertFalse(wording.contains("p. 12"));
        assertFalse(wording.contains("ipsissima verba"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsAnAnchorDeclarationAndTheNamingOfACrossReference(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                [[intro]]
                == Introduction

                %s, see <<intro,the opening part>>.
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("intro"));
        assertTrue(wording.contains("opening part"));
        assertTrue(wording.contains("Introduction"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void dropsACrossReferenceThatShowsNoWordingOfItsOwn(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                [[intro]]
                == Introduction

                %s, see <<intro>> and xref:#intro[].
                """.formatted(KEPT)
        );
        assertFalse(wording.contains("intro"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void keepsTheWordsAnInlineAnchorLabelsAPlaceWith(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            "%s in the [[init-resource,an initialization resource]] it names.%n".formatted(KEPT)
        );
        assertFalse(wording.contains("init-resource"));
        assertTrue(wording.contains("an initialization resource"));
        assertTrue(wording.contains(KEPT));
    }

    /*
     * An anchor labeling a place with nothing shows a reader nothing, so the whole of it is markup.
     */
    @Test
    void dropsAnInlineAnchorLabellingAPlaceWithNothing(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace, "%s in the [[init-resource]] it names.%n".formatted(KEPT)
        );
        assertFalse(wording.contains("init-resource"));
        assertTrue(wording.contains(KEPT));
    }

    @Test
    void retainsAStandaloneAnchorsAuthoredReferenceLabel(@TempDir Path workspace) {
        DocumentSource sources = new Fixtures(workspace).sources(
            "[[init-resource,an initialization resource]]%n== Initialization%n".formatted()
        );
        assertFalse(new AuthorWording(sources).excluded().contains(1));
        assertTrue(new AuthorWording(sources).text().contains("an initialization resource"));
    }

    @Test
    void keepsTheWordingOfHeadingsListItemsAndTableCells(@TempDir Path workspace) {
        String wording = wordingOf(
            workspace,
            """
                == A heading of its own

                * a written list item

                |===
                |a written table cell
                |===
                """
        );
        assertTrue(wording.contains("A heading of its own"));
        assertTrue(wording.contains("a written list item"));
        assertTrue(wording.contains("a written table cell"));
    }

    @Test
    void masksWithoutMovingAnyRemainingWordAwayFromItsColumn(@TempDir Path workspace) {
        String written = "Read `the manual` before %s.".formatted(KEPT);
        DocumentSource masked = new AuthorWording(
            new Fixtures(workspace).sources(written + System.lineSeparator())
        ).masked();
        String read = masked.at(1).text();
        assertEquals(written.length(), read.length());
        assertEquals(written.indexOf(KEPT), read.indexOf(KEPT));
        assertFalse(read.contains("manual"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
            He calls it "`white`" in `code` here.|He calls it " white " in        here.
            Nazywa to '`białym`' w `kodzie` tutaj.|Nazywa to ' białym ' w          tutaj.
            The patients`' views and `code` stay.|The patients'  views and        stay.
            Poradnik Patients`' Guide i `kod` zostają.|Poradnik Patients'  Guide i       zostają.
            """
    )
    void readsQuotationMarksAndApostrophesAsPunctuationAroundWording(
        String written, String read, @TempDir Path workspace
    ) {
        assertEquals(read, maskedOf(workspace, written).masked().at(1).text());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
            He calls it "`white`" in `code` here.|He calls it "       " in        here.|He calls it   white   in        here.
            Nazywa to '`białym`' tutaj.|Nazywa to '        ' tutaj.|Nazywa to   białym   tutaj.
            The patients`' "`own`" views.|The patients'  "     " views.|The patients'    own   views.
            """
    )
    void leavesQuotationsOutOfGrammarAndTheirMarksOutOfWords(
        String written, String unquoted, String opened, @TempDir Path workspace
    ) {
        AuthorWording wording = maskedOf(workspace, written);
        assertEquals(unquoted, wording.maskedWithoutQuotations().at(1).text());
        assertEquals(opened, wording.maskedWithQuotations().at(1).text());
    }

    private static AuthorWording maskedOf(Path workspace, String written) {
        return new AuthorWording(new Fixtures(workspace).sources(written + System.lineSeparator()));
    }

    private static DocumentSource sourcesWithIncludedFields(Path root) {
        Fixtures fixtures = new Fixtures(root);
        fixtures.written("entry.adoc", ". [[record,Record]]_Record_\ninclude::fields.adoc[]\n");
        fixtures.written("fields.adoc", "[horizontal.source-fields]\nTitle:: Record\nBy:: email\n");
        return fixtures.sources(
            """
                == Body
                Root line two.
                Root line three.

                [[sources]]
                == Sources

                include::entry.adoc[]
                """
        );
    }

    private static String wordingOf(Path workspace, CharSequence text) {
        return new AuthorWording(new Fixtures(workspace).sources(text)).text();
    }
}
