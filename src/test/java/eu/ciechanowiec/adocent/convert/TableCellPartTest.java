package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * How a converted DOCX reads inside a table cell and around the record of a source.
 *
 * <p>Prose set in a cell is justified the way prose outside one is, and a list set in a cell loses
 * the air an ordinary list is given, because a cell is narrow and the space a page hands out reads
 * as a gap in it. Neither shaping reaches text a cell only shows rather than says: source code keeps
 * the ragged edge it is read by, and the heading of a column keeps the edge it was written with, since
 * a heading that wraps would otherwise have its words spread across the column.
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
    void justifiesACellOfProseAndLeavesACellOfCodeOrOfColumnHeadingAsItStands() {
        String prose = cell("", "");
        String code = cell("<w:pStyle w:val=\"SourceCode\" />", "");
        String heading = cell("", "<w:rPr><w:b /></w:rPr>");
        assertEquals(
            List.of(prose.replace(LEFT, "<w:jc w:val=\"both\" />"), code, heading),
            Stream.of(prose, code, heading).map(new JustifiedTableCells()::applied).toList()
        );
    }

    @Test
    void takesTheAirOutFromAroundEveryItemOfAListSetInACell() {
        String item = cell("<w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"3\" /></w:numPr>", "");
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
     * A table of one cell holding one paragraph, which declares whichever properties and runs are
     * named and is aligned to the left edge the way the converter aligns everything it writes.
     */
    private static String cell(String properties, String runs) {
        return "<w:tbl><w:tr><w:tc><w:p><w:pPr>%s%s</w:pPr><w:r>%s<w:t>Cell</w:t></w:r>"
            .formatted(properties, LEFT, runs) + "</w:p></w:tc></w:tr></w:tbl>";
    }

    /*
     * One paragraph asking for the gap a record of a source is set off by.
     */
    private static String spaced() {
        return PROSE.replace("</w:pPr>", GAP + "</w:pPr>");
    }
}
