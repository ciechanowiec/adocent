package eu.ciechanowiec.adocent.convert.docx.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * What the table corrections do to the tables the fixture corpus never draws.
 *
 * <p>A converted table always carries a grid, a width and cells with a measure of their own, so the
 * corrections meet nothing else in the corpus. The readings around that one decide whether a table is
 * fitted to the page at all: a table drawn with no grid, a table whose columns measure nothing, a
 * table already indented, and the record table of a source fields list, which is the one table the
 * corrections deliberately leave where it stands rather than push in by a cell margin.
 */
class TablePartTest {

    private static final String CELL
        = "<w:tc><w:tcPr><w:tcW w:w=\"1000\" w:type=\"dxa\" /></w:tcPr>"
            + "<w:p><w:r><w:t>Cell</w:t></w:r></w:p></w:tc>";

    private static final String ROW = "<w:tr>" + CELL + CELL + "</w:tr>";

    private static final String GRID
        = "<w:tblGrid><w:gridCol w:w=\"1000\" /><w:gridCol w:w=\"1000\" /></w:tblGrid>";

    private static final String TABLE
        = "<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\" /></w:tblPr>" + GRID + ROW + "</w:tbl>";

    private static final String RECORDS
        = "<w:tbl><w:tblPr>" + WordTable.recordStyle() + "<w:tblW w:w=\"0\" w:type=\"auto\" /></w:tblPr>"
            + GRID + ROW + "</w:tbl>";

    private static final String HEADING
        = "<w:p><w:pPr><w:pStyle w:val=\"Heading2\" /></w:pPr><w:r><w:t>Title</w:t></w:r></w:p>";

    private static final String PROSE
        = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:t>Prose</w:t></w:r></w:p>";

    private static final String ANCHOR_START = "<w:bookmarkStart w:id=\"7\" w:name=\"sample-table\" />";

    private static final String ANCHOR_END = "<w:bookmarkEnd w:id=\"7\" />";

    private static String fitted(String width, String columns, String cells, String table) {
        return table.replace("<w:tblW w:w=\"0\" w:type=\"auto\" />", width)
            .replace("<w:gridCol w:w=\"1000\" />", columns)
            .replace("w:w=\"1000\" w:type=\"dxa\"", cells);
    }

    private static String spaced(String edge) {
        return PROSE.replace("</w:pPr>", "<w:spacing w:" + edge + "=\"200\" /></w:pPr>");
    }

    @Test
    void leavesATableThatDrawsNoGridWhereItStands() {
        assertEquals(TABLE.replace(GRID, ""), new FittedTableWidths().applied(TABLE.replace(GRID, "")));
    }

    @Test
    void leavesATableWhoseColumnsMeasureNothingWhereItStands() {
        String measureless = TABLE.replace("w:w=\"1000\" />", "w:w=\"0\" />");
        assertEquals(measureless, new FittedTableWidths().applied(measureless));
    }

    @Test
    void fitsATableToThePageAndPushesItInByOneCellMargin() {
        assertEquals(
            fitted(
                "<w:tblW w:w=\"9026\" w:type=\"dxa\" /><w:tblInd w:w=\"108\" w:type=\"dxa\" />",
                "<w:gridCol w:w=\"4513\" />", "w:w=\"4513\" w:type=\"dxa\"", TABLE
            ),
            new FittedTableWidths().applied(TABLE)
        );
    }

    @Test
    void fitsATableToWhatIsLeftOfThePageWhereItIsAlreadyIndented() {
        String indented = TABLE.replace(
            "<w:tblW w:w=\"0\" w:type=\"auto\" />",
            "<w:tblW w:w=\"0\" w:type=\"auto\" /><w:tblInd w:w=\"500\" w:type=\"dxa\" />"
        );
        assertEquals(
            fitted(
                "<w:tblW w:w=\"8526\" w:type=\"dxa\" />", "<w:gridCol w:w=\"4263\" />",
                "w:w=\"4263\" w:type=\"dxa\"", indented
            ).replace("<w:tblInd w:w=\"500\"", "<w:tblInd w:w=\"608\""),
            new FittedTableWidths().applied(indented)
        );
    }

    @Test
    void fitsTheRecordTableWithoutPushingItIn() {
        assertEquals(
            fitted(
                "<w:tblW w:w=\"9026\" w:type=\"dxa\" />", "<w:gridCol w:w=\"4513\" />",
                "w:w=\"4513\" w:type=\"dxa\"", RECORDS
            ),
            new FittedTableWidths().applied(RECORDS)
        );
    }

    @Test
    void evensOutNoCellOfTheRecordTable() {
        assertEquals(RECORDS, new SymmetricTableCells().applied(RECORDS));
    }

    @Test
    void evensOutNoCellThatWritesNotOneParagraph() {
        String empty = "<w:tbl><w:tr><w:tc><w:tcPr /></w:tc></w:tr></w:tbl>";
        assertEquals(empty, new SymmetricTableCells().applied(empty));
    }

    @Test
    void compactsNoListOfTheRecordTable() {
        assertEquals(RECORDS, new CompactTableCellLists().applied(RECORDS));
    }

    @Test
    void compactsNoCellParagraphThatNamesNoList() {
        assertEquals(TABLE, new CompactTableCellLists().applied(TABLE));
    }

    @Test
    void opensNoGapBetweenATableAndTheHeadingsAroundIt() {
        assertEquals(
            HEADING + TABLE + HEADING, new SymmetricTableMargins().applied(HEADING + TABLE + HEADING)
        );
    }

    @Test
    void opensNoGapAroundTheRecordTable() {
        assertEquals(
            PROSE + RECORDS + PROSE, new SymmetricTableMargins().applied(PROSE + RECORDS + PROSE)
        );
    }

    @Test
    void opensTheSameGapAboveATableAsBelowIt() {
        assertEquals(
            spaced("after") + TABLE + spaced("before"),
            new SymmetricTableMargins().applied(PROSE + TABLE + PROSE)
        );
    }

    @Test
    void opensTheSameGapAroundATableWhoseAnchorMarksStandBesideIt() {
        assertEquals(
            List.of(
                spaced("after") + TABLE + ANCHOR_END + spaced("before"),
                spaced("after") + ANCHOR_START + TABLE + ANCHOR_END + spaced("before")
            ),
            Stream.of(PROSE + TABLE + ANCHOR_END + PROSE, PROSE + ANCHOR_START + TABLE + ANCHOR_END + PROSE)
                .map(new SymmetricTableMargins()::applied).toList()
        );
    }

    @Test
    void opensNoGapBetweenAnAnchoredTableAndTheHeadingsOrTheRecordAroundIt() {
        List<String> anchored = List.of(
            HEADING + ANCHOR_START + TABLE + ANCHOR_END + HEADING,
            PROSE + ANCHOR_START + RECORDS + ANCHOR_END + PROSE
        );
        assertEquals(anchored, anchored.stream().map(new SymmetricTableMargins()::applied).toList());
    }

    @Test
    void recedesNoTableThatIsNoRecordOfASourceFieldsList() {
        assertEquals(TABLE, new SourceFieldsRecords().applied(TABLE));
    }

    @Test
    void recedesTheRecordTableNoSecondTime() {
        String receded = new SourceFieldsRecords().applied(RECORDS);
        assertEquals(receded, new SourceFieldsRecords().applied(receded));
    }

    @Test
    void emboldensTheFirstCellOfARecordRowAndNoCellOfARowWithoutOne() {
        String rowless = RECORDS.replace(ROW, "<w:tr></w:tr>");
        assertEquals(
            List.of(true, false),
            List.of(
                new SourceFieldsRecords().applied(RECORDS).contains("<w:b />"),
                new SourceFieldsRecords().applied(rowless).contains("<w:b />")
            )
        );
    }
}
