package eu.ciechanowiec.adocent.rule.source.workbook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Both workbook formats are read as the cells of their worksheets in the order of the grid, each cell
 * as the file stores it, and the cells a sheet address names are one stretch of that text.
 */
class WorkbookCellsTest {

    private static final String SHEETS = "<sheet name=\"Notes\" sheetId=\"2\" r:id=\"rId2\"/>"
        + "<sheet name=\"Chart\" sheetId=\"9\" r:id=\"rId90\"/>"
        + "<sheet name=\"Prices\" sheetId=\"1\" state=\"hidden\" r:id=\"rId1\"/>";

    private static final String PRICES = "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c>"
        + "<c r=\"B1\" t=\"s\"><v>1</v></c></row>"
        + "<row r=\"2\"><c r=\"A2\" t=\"s\"><v>2</v></c><c r=\"B2\" s=\"1\"><v>59.8</v></c>"
        + "<c r=\"C2\" t=\"n\"><v>46162</v></c><c r=\"D2\" t=\"b\"><v>1</v></c></row>"
        + "<row><c t=\"str\"><f>A2&amp;\" in stock\"</f><v>Oak chair in stock</v></c><c><f>B2*2</f><v>119.6</v></c>"
        + "<c t=\"e\"><v>#DIV/0!</v></c><c><f>B2*3</f><v></v></c></row>"
        + "<row r=\"6\"><c r=\"A6\" t=\"inlineStr\"><is><r><t>Week</t></r><r><rPr><b/></rPr><t>ly</t></r>"
        + "<rPh sb=\"0\" eb=\"1\"><t>WEEKLY</t></rPh><r><t xml:space=\"preserve\"> reviews apply.</t></r></is></c>"
        + "<c r=\"B6\" t=\"s\"><v>7</v></c><c r=\"C6\"/></row>";

    private static final String NOTES = "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>3</v></c></row>"
        + "<row r=\"3\"><c r=\"C3\" t=\"s\"><v>2</v></c></row>";

    private static final List<String> SHARED = List.of(
        "<t>Item</t>", "<t>Price</t>", "<t>Oak chair</t>", "<r><t>Delivery is </t></r><r><t>weekly.</t></r>",
        "<t>Never used by any cell.</t>"
    );

    private static final String OPEN_PRICES = "<table:table table:name=\"Prices\">"
        + "<table:table-column table:number-columns-repeated=\"4\"/>"
        + "<table:table-header-rows><table:table-row><table:table-cell office:value-type=\"string\">"
        + "<text:p>Item</text:p></table:table-cell><table:table-cell office:value-type=\"string\">"
        + "<text:p>Price</text:p></table:table-cell></table:table-row></table:table-header-rows>"
        + "<table:table-row><table:table-cell office:value-type=\"string\"><text:p>Oak chair</text:p>"
        + "</table:table-cell><table:table-cell office:value-type=\"float\" office:value=\"59.8\">"
        + "<text:p>59.80</text:p></table:table-cell><table:table-cell office:value-type=\"date\" "
        + "office:date-value=\"2026-05-20\"><text:p>20 May 2026</text:p></table:table-cell></table:table-row>"
        + "<table:table-row table:number-rows-repeated=\"3\"><table:table-cell table:number-columns-repeated=\"2\" "
        + "office:value-type=\"string\"><text:p>ditto</text:p></table:table-cell><table:table-cell/></table:table-row>"
        + "<table:table-row-group><table:table-row><table:table-cell office:value-type=\"string\" "
        + "table:number-columns-spanned=\"2\"><office:annotation><dc:creator>Ann Reviewer</dc:creator>"
        + "<text:p>Checked against the catalog.</text:p></office:annotation><text:p>Prices include "
        + "<text:span>ta</text:span>x.</text:p><text:p>Delivery<text:s/>is<text:tab/>weekly.</text:p>"
        + "</table:table-cell><table:covered-table-cell/><table:table-cell office:value-type=\"percentage\" "
        + "office:value=\"0.25\"><text:p>25%</text:p></table:table-cell></table:table-row></table:table-row-group>"
        + "<table:table-row table:number-rows-repeated=\"1048570\"><table:table-cell "
        + "table:number-columns-repeated=\"16384\"/></table:table-row></table:table>";

    private static final String OPEN_NOTES = "<table:table table:name=\"Notes\"><table:table-row>"
        + "<table:table-cell office:value-type=\"string\"><text:p>Delivery is weekly.</text:p></table:table-cell>"
        + "</table:table-row></table:table>";

    private static final String ODS = ".ods";

    private static final String ROW_TWO = "sheet Prices, row 2";

    private static final Pattern RUN = Pattern.compile("\\s+");

    @Test
    void readsTheWorksheetsOfAnOfficeWorkbookInTheOrderTheWorkbookListsThem(@TempDir Path root) {
        WorkbookCells cells = office(root);
        assertEquals(List.of("Notes", "Prices"), cells.sheets());
        assertEquals(
            "Delivery is weekly. Oak chair Item Price Oak chair 59.8 46162 1 Oak chair in stock 119.6 #DIV/0! "
                + "Weekly reviews apply.",
            cells.text()
        );
    }

    @Test
    void placesEveryOfficeCellWhereItsRowAndReferenceOrItsPredecessorPutIt(@TempDir Path root) {
        WorkbookCells cells = office(root);
        assertEquals(
            List.of(
                "0:1:1", "0:3:3", "1:1:1", "1:1:2", "1:2:1", "1:2:2", "1:2:3", "1:2:4", "1:3:1", "1:3:2",
                "1:3:3", "1:6:1"
            ),
            CellSpans.of(cells).stream().map(WorkbookCellsTest::placed).toList()
        );
        assertEquals(
            List.of(false, false, false, false, false, true, true, true, false, true, false, false),
            CellSpans.of(cells).stream().map(span -> span.cell().numeric()).toList()
        );
    }

    @Test
    void readsTheCellsOfAnOpenWorkbookWithEveryRepetitionCounted(@TempDir Path root) {
        WorkbookCells cells = open(root);
        assertEquals(List.of("Prices", "Notes"), cells.sheets());
        assertEquals(
            "Item Price Oak chair 59.80 20 May 2026 ditto Prices include tax. Delivery is weekly. 25% "
                + "Delivery is weekly. Ann Reviewer Checked against the catalog.",
            cells.text()
        );
        assertEquals(
            List.of("0:1:1", "0:1:2", "0:2:1", "0:2:2", "0:2:3", "0:3-5:1-2", "0:6:1", "0:6:3", "1:1:1"),
            CellSpans.of(cells).stream().map(WorkbookCellsTest::placed).toList()
        );
    }

    @Test
    void keepsTheSearchedTextAsTheWholeFileSearchCollapsesIt(@TempDir Path root) {
        for (WorkbookCells cells : List.of(office(root), open(root))) {
            assertEquals(RUN.matcher(cells.text()).replaceAll(" ").strip(), cells.text());
        }
    }

    @Test
    void resolvesASheetNameExactlyThenInAnotherCaseWhenOnlyOneSheetFits() {
        WorkbookCells cells = new CellLayout().laid(List.of("Prices", "prices", "Notes"));
        assertEquals(List.of(0), cells.matching("Prices"));
        assertEquals(List.of(1), cells.matching("prices"));
        assertEquals(List.of(0, 1), cells.matching("PRICES"));
        assertEquals(List.of(2), cells.matching("NOTES"));
        assertEquals(List.of(), cells.matching("Budget"));
    }

    @Test
    void carriesAQuoteOnlyInTheNamedCellsAndNeverThroughPartOfANumber(@TempDir Path root) {
        WorkbookCells cells = office(root);
        assertTrue(cells.carries(1, address(ROW_TWO), "Oak chair 59.8"));
        assertTrue(cells.carries(1, address("sheet Prices, cell B2"), "59.8"));
        assertTrue(cells.carries(1, address("sheet Prices, rows 2-3"), "1 Oak chair in stock"));
        assertFalse(cells.carries(1, address("sheet Prices, row 3"), "Oak chair 59.8"));
        assertFalse(cells.carries(1, address("sheet Prices, cell A2"), "59.8"));
        assertFalse(cells.carries(1, address(ROW_TWO), "59"));
        assertFalse(cells.carries(1, address(ROW_TWO), "8 4616"));
        assertFalse(cells.carries(1, address("sheet Prices, row 4"), "Oak chair"));
        assertFalse(cells.carries(0, address("sheet Notes, row 2"), "Oak chair"));
        assertFalse(cells.carries(1, address(ROW_TWO), ""));
    }

    @Test
    void carriesAQuoteInEveryRowAndColumnARepeatedCellCovers(@TempDir Path root) {
        WorkbookCells cells = open(root);
        assertTrue(cells.carries(0, address("sheet Prices, row 4"), "ditto"));
        assertTrue(cells.carries(0, address("sheet Prices, cell B5"), "ditto"));
        assertFalse(cells.carries(0, address("sheet Prices, cell C5"), "ditto"));
        assertTrue(cells.carries(0, address("sheet Prices, cell A6"), "Prices include tax. Delivery is weekly."));
        assertFalse(cells.carries(0, address("sheet Prices, row 6"), "Checked against the catalog."));
        assertFalse(cells.carries(0, address(ROW_TWO), "59.8"));
        assertTrue(cells.carries(0, address(ROW_TWO), "59.80"));
    }

    @Test
    void namesThePlacesAQuoteStandsInByRowOrByCell(@TempDir Path root) {
        WorkbookCells cells = office(root);
        assertEquals(
            List.of("sheet Notes, row 3", "sheet Prices, row 2", "sheet Prices, row 3"),
            cells.places("Oak chair", false).stream().map(place -> place.in(Language.ENGLISH)).toList()
        );
        assertEquals(
            List.of("sheet Notes, cell C3", "sheet Prices, cell A2", "sheet Prices, cell A3"),
            cells.places("Oak chair", true).stream().map(place -> place.in(Language.ENGLISH)).toList()
        );
        assertEquals(
            List.of("sheet Prices, rows 2-3"), cells.places("1 Oak chair in stock", true).stream().map(
                place -> place.in(Language.ENGLISH)
            ).toList()
        );
        assertEquals(
            List.of("arkusz Prices, wiersze 2-3"),
            cells.places("1 Oak chair in stock", true).stream().map(place -> place.in(Language.POLISH)).toList()
        );
        assertEquals(List.of(), cells.places("Delivery is weekly. Oak chair Item", false));
        assertEquals(List.of(), cells.places("9.8", false));
        assertEquals(List.of(), open(root).places("Ann Reviewer", false));
    }

    @Test
    @SneakyThrows
    void keepsTextOutsideTheCellsOfAnOpenWorkbookApartFromThem(@TempDir Path root) {
        String odd = "Loose text.<table:table table:name=\"Odd\">Between rows.<table:table-row>Between cells."
            + "<text:soft-page-break/><table:table-cell table:number-columns-repeated=\"0\" "
            + "office:value-type=\"string\"><text:h/><table:table><table:table-row><table:table-cell>"
            + "<text:p>Nested.</text:p></table:table-cell></table:table-row></table:table>"
            + "<text:p>First<text:line-break/>line <office:annotation><text:p>Inline note.</text:p>"
            + "</office:annotation>ends.</text:p></table:table-cell><table:table-cell><text:p>B</text:p>"
            + "</table:table-cell></table:table-row></table:table>";
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ODS, WorkbookFiles.open(odd)))
        );
        assertEquals("Nested. First line ends. B Loose text. Between rows. Between cells. Inline note.", cells.text());
        assertEquals(List.of("0:1:1", "0:1:2"), CellSpans.of(cells).stream().map(WorkbookCellsTest::placed).toList());
        byte[] bodiless = WorkbookFiles.zipped(
            Map.of(
                "content.xml",
                "<office:document-content xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\"/>"
            )
        );
        Path empty = root.resolve(WorkbookFiles.written(root, ODS, bodiless));
        assertEquals(List.of(), WorkbookCells.read(empty).sheets());
    }

    @Test
    @SneakyThrows
    void keepsTheTextOfAParagraphInsideAFrameWithinTheParagraphAroundIt(@TempDir Path root) {
        String framed = "<table:table table:name=\"T\"><table:table-row><table:table-cell office:value-type=\"string\">"
            + "<text:p>Before <draw:frame><draw:text-box><text:p>Caption</text:p></draw:text-box></draw:frame> after "
            + "words.</text:p></table:table-cell></table:table-row></table:table>";
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ODS, WorkbookFiles.open(framed)))
        );
        assertEquals("Before Caption after words.", cells.text());
        assertTrue(cells.carries(0, address("sheet T, cell A1"), "Before Caption after words."));
    }

    @Test
    @SneakyThrows
    void keepsRepeatedRowsAndColumnsPastTheGridJustPastItWithoutWrappingTheCount(@TempDir Path root) {
        String rows = IntStream.range(0, 3)
            .mapToObj(
                index -> "<table:table-row table:number-rows-repeated=\"1048576\"><table:table-cell "
                    + "table:number-columns-repeated=\"16384\" office:value-type=\"string\"><text:p>c%d</text:p>"
                        .formatted(index)
                    + "</table:table-cell><table:table-cell office:value-type=\"string\"><text:p>r%d</text:p>"
                        .formatted(index)
                    + "</table:table-cell></table:table-row>"
            ).collect(Collectors.joining());
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(
                WorkbookFiles.written(
                    root, ODS, WorkbookFiles.open("<table:table table:name=\"T\">" + rows + "</table:table>")
                )
            )
        );
        assertEquals("c0 r0 c1 c2 r1 r2", cells.text());
        assertEquals(
            List.of(
                "0:1-1048576:1-16384", "0:1-1048576:16385", "0:1048577-2097152:1-16384", "0:1048577-2097152:1-16384",
                "0:1048577-2097152:16385", "0:1048577-2097152:16385"
            ),
            CellSpans.of(cells).stream().map(WorkbookCellsTest::placed).toList()
        );
        assertTrue(cells.carries(0, address("sheet T, cell XFD1048576"), "c0"));
        assertFalse(cells.carries(0, address("sheet T, row 1048576"), "r0"));
    }

    @Test
    @SneakyThrows
    void findsTheWorkbookPartThePackageNamesAndDecodesItsTargets(@TempDir Path root) {
        String main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
        String relations = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
        String packaged = "http://schemas.openxmlformats.org/package/2006/relationships";
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put(
            "_rels/.rels",
            "<Relationships xmlns=\"%s\"><Relationship Id=\"rId1\" Type=\"%s/officeDocument\" ".formatted(
                packaged, relations
            )
                + "Target=\"book/main%20part.xml\"/></Relationships>"
        );
        parts.put(
            "book/main part.xml",
            "<workbook xmlns=\"%s\" xmlns:r=\"%s\"><sheets><sheet name=\"S\" sheetId=\"1\" r:id=\"rA\"/>".formatted(
                main, relations
            )
                + "</sheets></workbook>"
        );
        parts.put(
            "book/_rels/main part.xml.rels",
            "<Relationships xmlns=\"%s\"><Relationship Id=\"rA\" Type=\"%s/worksheet\" ".formatted(packaged, relations)
                + "Target=\"sheets/my%20sheet+1%zz.xml\"/></Relationships>"
        );
        parts.put(
            "book/sheets/my%20sheet+1%zz.xml",
            "<worksheet xmlns=\"%s\"><sheetData><row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>Found me</t></is>"
                .formatted(main)
                + "</c></row></sheetData></worksheet>"
        );
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ".xlsx", WorkbookFiles.zipped(parts)))
        );
        assertEquals("Found me", cells.text());
    }

    @Test
    @SneakyThrows
    void setsAParagraphInsideAFrameApartFromTheTextAroundIt(@TempDir Path root) {
        String framed = "<table:table table:name=\"T\"><table:table-row><table:table-cell office:value-type=\"string\">"
            + "<text:p>Price<draw:frame><draw:text-box><text:p>Caption</text:p></draw:text-box></draw:frame>"
            + "list</text:p>"
            + "</table:table-cell></table:table-row></table:table>";
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ODS, WorkbookFiles.open(framed)))
        );
        assertEquals("Price Caption list", cells.text());
    }

    @Test
    @SneakyThrows
    void readsNumbersTooLongForTheGridAsIfTheyWereMissing(@TempDir Path root) {
        String rows = "<row r=\"99999999999\"><c r=\"A99999999999\" t=\"s\"><v>99999999999</v></c>"
            + "<c r=\"ZZZZZZZZZZ1\" t=\"inlineStr\"><is><t>Far</t></is></c></row><row><c t=\"s\"><v>-1</v></c>"
            + "<c t=\"inlineStr\"><is><t>Near</t></is></c></row>";
        WorkbookCells office = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ".xlsx", WorkbookFiles.office(SHEETS, List.of(rows, ""), SHARED)))
        );
        assertEquals("Far Near", office.text());
        assertEquals(
            List.of("1:1:16385", "1:2:2"), CellSpans.of(office).stream().map(WorkbookCellsTest::placed).toList()
        );
        String repeated = "<table:table table:name=\"T\"><table:table-row table:number-rows-repeated=\"99999999999\">"
            + "<table:table-cell table:number-columns-repeated=\"-3\" office:value-type=\"string\"><text:p>One</text:p>"
            + "</table:table-cell></table:table-row><table:table-row><table:table-cell office:value-type=\"string\">"
            + "<text:p>Two</text:p></table:table-cell></table:table-row></table:table>";
        WorkbookCells open = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ODS, WorkbookFiles.open(repeated)))
        );
        assertEquals(List.of("0:1:1", "0:2:1"), CellSpans.of(open).stream().map(WorkbookCellsTest::placed).toList());
    }

    @Test
    @SneakyThrows
    void readsNothingOutOfAWorkbookMissingItsParts(@TempDir Path root) {
        byte[] bare = WorkbookFiles.office("", List.of(), List.of());
        Path office = root.resolve(WorkbookFiles.written(root, ".xlsx", bare));
        assertEquals("", WorkbookCells.read(office).text());
        Path broken = root.resolve(WorkbookFiles.written(root, ODS, new byte[] {1, 2, 3}));
        assertThrows(IOException.class, () -> WorkbookCells.read(broken));
        Path empty = root.resolve(WorkbookFiles.PATH + "-empty.ods");
        Files.write(empty, bare);
        assertThrows(IOException.class, () -> WorkbookCells.read(empty));
    }

    @SneakyThrows
    private static WorkbookCells office(Path root) {
        byte[] bytes = WorkbookFiles.office(SHEETS, List.of(PRICES, NOTES), SHARED);
        return WorkbookCells.read(root.resolve(WorkbookFiles.written(root, ".xlsx", bytes)));
    }

    @SneakyThrows
    private static WorkbookCells open(Path root) {
        return WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, ODS, WorkbookFiles.open(OPEN_PRICES + OPEN_NOTES)))
        );
    }

    private static SheetAddress address(String locator) {
        return SheetAddress.read(locator).orElseThrow();
    }

    private static String placed(CellSpan span) {
        SheetCell cell = span.cell();
        return cell.sheet() + ":" + stretched(cell.rows()) + ":" + stretched(cell.columns());
    }

    private static String stretched(GridStretch stretch) {
        return stretch.first() == stretch.last()
            ? String.valueOf(stretch.first())
            : stretch.first() + "-" + stretch.last();
    }
}
