package eu.ciechanowiec.adocent.convert.docx.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A span of code inside a sentence is drawn as the chip the page draws.
 *
 * <p>A block of code is enclosed by {@link BoxedSourceCode} in a box of its own rather than by the
 * run it is written as, so a run standing inside a block is passed over rather than framed line by
 * line.
 */
class EnclosedCodeTest {

    private static final String SPAN
        = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>"
            + "<w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" /></w:rPr><w:t>Title</w:t></w:r></w:p>";

    private static final String BLOCK
        = "<w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /></w:pPr>"
            + "<w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" /></w:rPr><w:t>int a = 1;</w:t></w:r></w:p>";

    @Test
    void marksASpanOfCodeInASentence() {
        String marked = new EnclosedCodeSpans().applied(SPAN);
        assertTrue(marked.contains("<w:color w:val=\"1B3A6B\" />"), "the span takes its own ink");
        assertTrue(marked.contains("w:space=\"0\" w:color=\"B4C1D4\""), "the span is framed on the edge of its fill");
        assertTrue(marked.contains("w:fill=\"F3F6FB\""), "the span is filled");
        assertTrue(
            marked.indexOf("<w:color") < marked.indexOf("<w:bdr"),
            "the ink of a run is written before the frame around it"
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Heading1", "Heading3", "Heading9"})
    void framesASpanInAHeadingWithoutFillingTheHeightOfItsLine(String style) {
        String marked = new EnclosedCodeSpans().applied(SPAN.replace("BodyText", style));
        assertTrue(marked.contains("w:space=\"0\" w:color=\"B4C1D4\""), marked);
        assertTrue(marked.contains("<w:color w:val=\"1B3A6B\" />"), marked);
        assertFalse(marked.contains("<w:shd "), marked);
    }

    @Test
    void passesOverARunInsideABlockOfCode() {
        assertEquals(BLOCK, new EnclosedCodeSpans().applied(BLOCK));
    }

    @Test
    void marksASpanOnceOnly() {
        String once = new EnclosedCodeSpans().applied(SPAN);
        assertEquals(once, new EnclosedCodeSpans().applied(once));
    }

    @Test
    void leavesARunThatIsNotCodeAlone() {
        String prose = "<w:p><w:r><w:rPr><w:b /></w:rPr><w:t>Prose</w:t></w:r></w:p>";
        String marked = new EnclosedCodeSpans().applied(prose);
        assertEquals(prose, marked);
        assertFalse(marked.contains("<w:bdr "), "nothing but a span of code is framed");
    }

    @Test
    void leavesTheRecordOfASourceInPlainMonospace() {
        String sourceRecord = "<w:tbl><w:tblPr>" + WordTable.recordStyle() + "</w:tblPr>"
            + "<w:tr><w:tc>" + SPAN + "</w:tc></w:tr></w:tbl>";
        assertEquals(sourceRecord, new EnclosedCodeSpans().applied(sourceRecord));
    }

    @Test
    void marksASpanInAnOrdinaryTable() {
        String table = "<w:tbl><w:tblPr><w:tblStyle w:val=\"plain\" /></w:tblPr>"
            + "<w:tr><w:tc>" + SPAN + "</w:tc></w:tr></w:tbl>";
        assertTrue(new EnclosedCodeSpans().applied(table).contains("w:fill=\"F3F6FB\""), table);
    }
}
