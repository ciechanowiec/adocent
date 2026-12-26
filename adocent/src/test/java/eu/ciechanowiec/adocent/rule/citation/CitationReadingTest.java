package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * What the scan of a line makes of a marker that is not written the way a marker is written.
 *
 * <p>The two readings below are the two ends of that scan. A marker whose bracket is never closed
 * is not a footnote at all, and a marker standing in a line that goes on into another sentence
 * covers the sentence it stands in rather than everything the line says.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CitationReadingTest {

    private static final String UNCLOSED = """
        = Notes

        A record lasts 90 days.footnote:a[<<s>>: "x"
        """;

    private static final String FOLLOWED = """
        = Notes

        A day. A record lasts 90 days.footnote:a[<<s>>: "x"]. It ends.
        """;

    private static final String REFERENCE = """
        = Notes

        A recommendation follows xref:#an-04[the advice].footnote:a[<<s>>: "x"]
        """;

    private final Language language;

    CitationReadingTest(Language language) {
        this.language = language;
    }

    @Test
    void retainsTheClaimOfALiveCitationInsideAQuotationBlock(@TempDir Path root) {
        String text = """
            = Notes

            [quote]
            ____
            The gate is open.footnote:[<<source>>, line 1: \
            "+The gate is open.+".]
            ____

            [[sources]]
            == Sources

            . [[source,Record]]_Record_
            [horizontal.source-fields]
            Title:: Record
            Type:: Report
            """;
        List<CitedFootnote> notes = new CitationReading(new CitationWorkspace(root, this.language).parsed(text))
            .footnotes();
        assertEquals(1, notes.size());
        assertTrue(notes.getFirst().citation());
        assertEquals("The gate is open.", notes.getFirst().claim().strip());
    }

    @Test
    void keepsAnAttachedTableRowOutOfTheNextRowsClaim(@TempDir Path root) {
        String text = """
            = Notes

            . The steps are:
            +
            [cols="3,2",options="header"]
            |===
            |Step |Month
            |Order |Mayfootnote:plan[<<source>>, line 1: "+order in May+".]
            |Assembly |after step two
            |Delivery |Junefootnote:plan[]
            |===
            . The order is fixed.

            [[sources]]
            == Sources

            . [[source,Record]]_Record_
            [horizontal.source-fields]
            Title:: Record
            Type:: Report
            """;
        List<CitedFootnote> notes = new CitationReading(new CitationWorkspace(root, this.language).parsed(text))
            .footnotes();
        assertEquals(
            List.of("May", "June"), notes.stream().map(note -> note.claim().strip()).toList()
        );
    }

    @Test
    void readsNoFootnoteOutOfAMarkerWhoseBracketIsNeverClosed(@TempDir Path root) {
        CitationReading reading = new CitationReading(new CitationWorkspace(root, this.language).parsed(UNCLOSED));
        assertEquals(List.of(), reading.footnotes());
    }

    @Test
    void readsTheClaimOfAMarkerAsTheSentenceItStandsIn(@TempDir Path root) {
        CitationReading reading = new CitationReading(new CitationWorkspace(root, this.language).parsed(FOLLOWED));
        assertEquals(
            List.of("A record lasts 90 days."),
            reading.footnotes().stream().map(CitedFootnote::claim).toList()
        );
    }

    @Test
    void readsAClaimWithoutTheNamingOfItsCrossReference(@TempDir Path root) {
        String claim = new CitationReading(new CitationWorkspace(root, this.language).parsed(REFERENCE))
            .footnotes()
            .getFirst()
            .claim();
        assertFalse(claim.contains("an-04"));
        assertTrue(claim.contains("the advice"));
    }
}
