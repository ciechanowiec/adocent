package eu.ciechanowiec.adocent.convert.docx.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import org.junit.jupiter.api.Test;

/**
 * How a converted DOCX reads inside a table cell and around the record of a source.
 *
 * <p>A list set in a cell loses the air an ordinary list is given, because a cell is narrow and the
 * space a page hands out reads as a gap in it.
 *
 * <p>The record of where a bibliography entry came from stands apart. It is left exactly as the
 * converter wrote it, and instead the paragraph on either side of it is given the same space, so a
 * record recedes evenly rather than hugging whichever paragraph happens to follow it.
 */
class TableCellPartTest {

    private static final String LEFT = "<w:jc w:val=\"left\" />";

    private static final String GAP = "<w:spacing w:before=\"120\" w:after=\"120\" />";

    private static final String PROSE
        = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:t>Prose</w:t></w:r></w:p>";

    private static final String TABLE = "<w:tbl><w:tblPr><w:tblStyle w:val=\"plain\" /></w:tblPr></w:tbl>";

    private static final String RECORDS
        = "<w:tbl><w:tblPr>" + WordTable.recordStyle() + "</w:tblPr></w:tbl>";

    @Test
    void takesTheAirOutFromAroundEveryItemOfAListSetInACell() {
        String item = "<w:tbl><w:tr><w:tc><w:p><w:pPr>"
            + "<w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"3\" /></w:numPr>" + LEFT
            + "</w:pPr><w:r><w:t>Cell</w:t></w:r></w:p></w:tc></w:tr></w:tbl>";
        assertEquals(
            item.replace("</w:numPr>", "</w:numPr><w:spacing w:before=\"0\" w:after=\"0\" />"),
            new CompactTableCellLists().applied(item)
        );
    }

    @Test
    void opensTheSameGapOnEitherSideOfEveryRecordOfASource() {
        assertEquals(
            spaced() + RECORDS + spaced() + TABLE + spaced() + RECORDS + spaced(),
            new EqualizedRecordGaps().applied(
                PROSE + RECORDS + PROSE + TABLE + PROSE + RECORDS + PROSE
            )
        );
    }

    @Test
    void opensNoSecondGapBesideARecordThatAlreadyStandsEvenly() {
        String once = new EqualizedRecordGaps().applied(PROSE + RECORDS + PROSE);
        assertEquals(once, new EqualizedRecordGaps().applied(once));
    }

    /*
     * One paragraph asking for the gap a record of a source is set off by.
     */
    private static String spaced() {
        return PROSE.replace("</w:pPr>", GAP + "</w:pPr>");
    }
}
