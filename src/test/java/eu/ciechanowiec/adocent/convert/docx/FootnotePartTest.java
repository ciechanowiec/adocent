package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.note.AlignedFootnoteContinuations;
import eu.ciechanowiec.adocent.convert.docx.note.SpacedFootnoteNumbers;
import org.junit.jupiter.api.Test;

/**
 * What the footnote corrections do to the notes the converter can write and the fixture cannot.
 *
 * <p>The differential fixture is converted by the DOCX writer, which writes one canonical shape of a
 * note: a single paragraph opening with a reference mark and a tab. The corrections are written for
 * the shapes a document can reach around that one, and those are met here instead: a note the converter
 * separated with a space of its own, a note whose body runs over a second paragraph, and a
 * placeholder the writer italicized so that the reader would fill it in.
 */
class FootnotePartTest {

    private static final String NUMBER
        = "<w:r><w:rPr><w:rStyle w:val=\"FootnoteAnchor\" /></w:rPr><w:footnoteRef /></w:r>";

    private static final String SEPARATOR = "<w:r><w:tab /></w:r>";

    private static final String OPENING = "<w:r><w:t xml:space=\"preserve\">";

    private static final String BODY = "Body</w:t></w:r></w:p>";

    private static final String SEPARATED = "<w:p>" + NUMBER + SEPARATOR + OPENING + BODY;

    private static final String STYLE = "<w:pStyle w:val=\"FootnoteText\" />";

    private static final String ALIGNED = STYLE + "<w:ind w:left=\"260\" w:hanging=\"0\" />";

    private static final String MARKED = "<w:p><w:pPr>" + STYLE + "</w:pPr>" + NUMBER + "</w:p>";

    private static final String INDENTED
        = "<w:p><w:pPr>" + STYLE + "<w:ind w:left=\"0\" /></w:pPr><w:r><w:t>Indented</w:t></w:r></w:p>";

    private static final String PROSE
        = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:t>Prose</w:t></w:r></w:p>";

    private static final String SECOND = "<w:p><w:pPr>" + STYLE + "</w:pPr><w:r><w:t>Second</w:t></w:r></w:p>";

    private static final String ITALIC = "<w:rPr><w:i /><w:iCs /></w:rPr>";

    private static final String FILLED = "<w:r>" + ITALIC + "<w:t>[name]</w:t></w:r>";

    private static final String HIGHLIGHTED
        = "<w:r><w:rPr><w:highlight w:val=\"yellow\" /></w:rPr><w:t>[name]</w:t></w:r>";

    private static final String SPOKEN = "<w:r>" + ITALIC + "<w:t>ordinary prose</w:t></w:r>";

    private static final String LOUD = "<w:r><w:rPr><w:b /></w:rPr><w:t>[loud]</w:t></w:r>";

    private static final String DONE
        = "<w:r><w:rPr><w:i /><w:highlight w:val=\"yellow\" /></w:rPr><w:t>[done]</w:t></w:r>";

    @Test
    void writesTheSeparatorItselfOverTheSpaceRunTheConverterWrote() {
        assertEquals(
            SEPARATED,
            new SpacedFootnoteNumbers().applied(
                "<w:p>" + NUMBER + "<w:r><w:t xml:space=\"preserve\"> </w:t></w:r>" + OPENING + " " + BODY
            )
        );
    }

    @Test
    void writesTheSeparatorItselfOverTheTabRunTheConverterWrote() {
        assertEquals(
            SEPARATED,
            new SpacedFootnoteNumbers().applied(
                "<w:p>" + NUMBER + "<w:r><w:rPr><w:i /></w:rPr><w:tab /></w:r>" + OPENING + BODY
            )
        );
    }

    @Test
    void indentsOnlyTheNoteParagraphOpeningWithNeitherAMarkNorAnIndentOfItsOwn() {
        assertEquals(
            MARKED + INDENTED + PROSE + SECOND.replace(STYLE, ALIGNED),
            new AlignedFootnoteContinuations().applied(MARKED + INDENTED + PROSE + SECOND)
        );
    }

    @Test
    void highlightsOnlyThePlaceholderItalicizedAndNotHighlightedAlready() {
        assertEquals(
            HIGHLIGHTED + SPOKEN + LOUD + DONE,
            new HighlightedPlaceholders().applied(FILLED + SPOKEN + LOUD + DONE)
        );
    }

    @Test
    void writesThePropertiesOfARunThatHighlightsWithoutAnyOfItsOwn() {
        assertEquals(
            HIGHLIGHTED,
            new HighlightedPlaceholders().applied("<w:r><w:i /><w:t>[name]</w:t></w:r>")
        );
    }
}
