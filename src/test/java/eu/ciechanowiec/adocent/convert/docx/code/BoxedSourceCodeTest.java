package eu.ciechanowiec.adocent.convert.docx.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import org.junit.jupiter.api.Test;

/**
 * A block of code is written into a cell of its own, which is what lets the fill reach the edge and
 * the code stand clear of it.
 */
class BoxedSourceCodeTest {

    private static final BoxedSourceCode BOXES = new BoxedSourceCode(NumberingLevels.in(""));

    private static final String OPENING = "<w:document><w:body>";

    private static final String CLOSING = "</w:body></w:document>";

    private static final String BLOCK
        = "<w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /><w:ind w:left=\"540\" /></w:pPr>"
            + "<w:r><w:t>int a = 1;</w:t></w:r></w:p>";

    private static final String PROSE
        = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:t>Prose</w:t></w:r></w:p>";

    @Test
    void writesTheBlockIntoACellOfItsOwn() {
        String boxed = BOXES.applied(OPENING + BLOCK + CLOSING);
        assertTrue(boxed.contains("<w:tbl>"), boxed);
        assertTrue(boxed.contains("w:fill=\"F6F8FA\""), boxed);
        assertTrue(boxed.contains("w:sz=\"18\" w:space=\"0\" w:color=\"1B3A6B\""), boxed);
        assertTrue(boxed.contains("<w:tblCellMar>"), boxed);
        assertTrue(boxed.contains("int a = 1;"), boxed);
    }

    @Test
    void takesTheIndentOffTheBlockAndGivesItToTheBox() {
        String boxed = BOXES.applied(OPENING + BLOCK + CLOSING);
        assertFalse(boxed.contains("<w:ind w:left=\"540\" />"), boxed);
        assertTrue(boxed.contains("<w:tblInd "), boxed);
    }

    @Test
    void leavesEveryParagraphThatIsNoBlockOfCode() {
        String written = OPENING + PROSE + CLOSING;
        assertEquals(written, BOXES.applied(written));
    }

    @Test
    void leavesADocumentThatWritesNoBlockOfCodeUntouched() {
        String written = OPENING + PROSE + PROSE + CLOSING;
        assertEquals(written, BOXES.applied(written));
    }

    @Test
    void closesTheRoomTheBlockWasGivenWithALineBehindTheBox() {
        String boxed = BOXES.applied(OPENING + BLOCK + CLOSING);
        assertTrue(boxed.contains("</w:tbl><w:p><w:pPr><w:spacing "), boxed);
    }

    @Test
    void boxesEveryBlockOfADocumentThatCarriesSeveral() {
        String boxed = BOXES.applied(OPENING + BLOCK + PROSE + BLOCK + CLOSING);
        assertEquals(2, boxed.split("<w:tbl>", -1).length - 1, boxed);
    }
}
