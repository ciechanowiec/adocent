package eu.ciechanowiec.adocent.convert.docx.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Link markup, rather than the words in a code span, chooses its frame.
 */
class LinkedCodeTest {

    private static final String CLOSING = "</w:p>";

    private static final String RUN = "<w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" />"
        + "<w:u w:val=\"single\" /></w:rPr><w:t>sample-token</w:t></w:r>";

    private static final String LINK = "<w:hyperlink w:anchor=\"sample-target\">" + RUN + "</w:hyperlink>";

    private static final String BORDER = "<w:bdr w:val=\"single\" w:sz=\"8\""
        + " w:space=\"0\" w:color=\"1B3A6B\" />";

    @ParameterizedTest
    @ValueSource(strings = {"w:anchor=\"sample-target\"", "r:id=\"fixture-relationship\""})
    void framesInternalAndExternalCodeLinksWithoutAnUnderline(String destination) {
        String link = "<w:hyperlink " + destination + ">" + RUN + "</w:hyperlink>";
        String written = new EnclosedCodeSpans().applied("<w:p>" + link + RUN + CLOSING);
        assertTrue(written.contains(destination), written);
        String marked = written.substring(written.indexOf("<w:hyperlink"), written.indexOf("</w:hyperlink>"));
        assertTrue(marked.contains(BORDER), marked);
        assertTrue(marked.contains("<w:u w:val=\"none\" />"), marked);
        assertFalse(marked.contains("<w:u w:val=\"single\" />"), marked);
        assertTrue(written.substring(written.indexOf("</w:hyperlink>")).contains("w:color=\"B4C1D4\""), written);
        assertEquals(written, new EnclosedCodeSpans().applied(written));
    }

    @Test
    void preservesOrdinaryLinksBlocksMetadataAndExplicitFrames() {
        String ordinary = "<w:p>" + LINK.replace("VerbatimChar", "Hyperlink") + CLOSING;
        String block = "<w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /></w:pPr>" + LINK + CLOSING;
        String metadata = "<w:tbl><w:tblPr>" + WordTable.recordStyle() + "</w:tblPr>"
            + "<w:tr><w:tc><w:p>" + LINK + "</w:p></w:tc></w:tr></w:tbl>";
        String framed = "<w:p>" + LINK.replace("</w:rPr>", BORDER + "</w:rPr>") + CLOSING;
        List<String> originals = List.of(ordinary, block, metadata, framed);
        assertEquals(originals, originals.stream().map(new EnclosedCodeSpans()::applied).toList());
    }

    @Test
    void framesACodeLinkInAHeadingWithoutAFillOrAnUnderline() {
        String heading = "<w:p><w:pPr><w:pStyle w:val=\"Heading2\" /></w:pPr>" + LINK + CLOSING;
        String written = new EnclosedCodeSpans().applied(heading);
        assertTrue(written.contains(BORDER), written);
        assertTrue(written.contains("<w:u w:val=\"none\" />"), written);
        assertFalse(written.contains("<w:shd "), written);
    }

    @Test
    void framesNoteLinksWithoutChangingUnlinkedNoteCode() {
        String note = "<w:p>" + LINK + RUN + CLOSING;
        String written = new EnclosedCodeSpans(true).applied(note);
        assertTrue(written.contains(BORDER), written);
        assertTrue(written.endsWith(RUN + CLOSING), written);
    }

    @Test
    void givesOnlyTableParagraphsWithCodeLinksMoreLeading() {
        String table = "<w:tbl><w:tr><w:tc><w:p>" + LINK + "</w:p><w:p>" + RUN + CLOSING
            + "</w:tc></w:tr></w:tbl>";
        String written = new EnclosedCodeSpans().applied(table);
        assertTrue(written.contains("w:line=\"300\""), written);
        assertTrue(written.contains("w:lineRule=\"auto\""), written);
        assertEquals(1, written.split("<w:spacing", -1).length - 1);
        assertFalse(new EnclosedCodeSpans().applied("<w:p>" + LINK + CLOSING).contains("<w:spacing"));
    }
}
