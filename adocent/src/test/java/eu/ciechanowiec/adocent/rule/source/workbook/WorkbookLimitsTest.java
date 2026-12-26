package eu.ciechanowiec.adocent.rule.source.workbook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.rule.source.markup.BoundedInput;
import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A workbook built to be far larger once read than on disk is read as no text rather than taking the
 * memory of the run, and a worksheet part named by many sheets is read once.
 */
class WorkbookLimitsTest {

    private static final int MEBIBYTE = 1024 * 1024;

    private static final String XLSX = ".xlsx";

    private static final int CELLS = 5_000;

    private static final String ROW = "<row/>";

    private static final String MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    private static final String RELATIONSHIPS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    @Test
    void refusesAWorkbookWhoseSharedStringFansOutPastTheCharacterLimit(@TempDir Path root) {
        Path file = root.resolve(WorkbookFiles.written(root, XLSX, HostileWorkbooks.fanout()));
        IOException refused = assertThrows(IOException.class, () -> WorkbookCells.read(file));
        assertEquals("The workbook holds more than 2000000 cells or 32000000 characters of text", refused.getMessage());
    }

    @Test
    void refusesAWorkbookOfMoreCellsThanTheCellLimit(@TempDir Path root) {
        Path file = root.resolve(WorkbookFiles.written(root, XLSX, HostileWorkbooks.crowded()));
        assertThrows(IOException.class, () -> WorkbookCells.read(file));
    }

    @Test
    @SneakyThrows
    void readsAWorksheetPartNamedByManySheetsOnceUnderTheFirstName(@TempDir Path root) {
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, XLSX, HostileWorkbooks.amplified()))
        );
        assertEquals(List.of("S0"), cells.sheets());
        assertEquals(CELLS, CellSpans.of(cells).size());
    }

    @Test
    @SneakyThrows
    void neitherKeepsNorCountsCellsHoldingNothingButAStyle(@TempDir Path root) {
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, XLSX, HostileWorkbooks.styledEmpties()))
        );
        assertEquals("Oak chair 59.8", cells.text());
        assertEquals(2, cells.table().size());
    }

    @Test
    @SneakyThrows
    void readsATargetNoFileSystemAcceptsAsLeadingToNoPart(@TempDir Path root) {
        String main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
        String packaged = "http://schemas.openxmlformats.org/package/2006/relationships";
        String book = "<workbook xmlns=\"%s\" xmlns:r=\"%s\"><sheets><sheet name=\"S\" sheetId=\"1\" r:id=\"rA\"/>"
            .formatted(main, RELATIONSHIPS) + "</sheets></workbook>";
        String sheet = "<worksheet xmlns=\"%s\"><sheetData><row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>x</t></is>"
            .formatted(main) + "</c></row></sheetData></worksheet>";
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put("xl/workbook.xml", book);
        parts.put(
            "xl/_rels/workbook.xml.rels",
            "<Relationships xmlns=\"%s\"><Relationship Id=\"rA\" Type=\"%s/worksheet\" ".formatted(
                packaged, RELATIONSHIPS
            )
                + "Target=\"worksheets/a%00:b%3Cc.xml\"/></Relationships>"
        );
        parts.put("xl/worksheets/a.xml", sheet);
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, XLSX, WorkbookFiles.zipped(parts)))
        );
        assertEquals(List.of("S"), cells.sheets());
        assertEquals("", cells.text());
        parts.put(
            "_rels/.rels",
            "<Relationships xmlns=\"%s\"><Relationship Id=\"rId1\" Type=\"%s/officeDocument\" ".formatted(
                packaged, RELATIONSHIPS
            )
                + "Target=\"/xl/../../%00workbook.xml\"/></Relationships>"
        );
        Path unnamed = root.resolve(WorkbookFiles.written(root, ".xlsx", WorkbookFiles.zipped(parts)));
        assertEquals(List.of(), WorkbookCells.read(unnamed).sheets());
    }

    @Test
    @SneakyThrows
    void laysOutCellsWrittenOutOfOrderInTheOrderOfTheGrid(@TempDir Path root) {
        String rows = "<row r=\"3\"><c r=\"B3\" t=\"inlineStr\"><is><t>third</t></is></c>"
            + "<c r=\"A3\" t=\"inlineStr\"><is><t>second</t></is></c></row>"
            + "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>first</t></is></c></row>";
        byte[] bytes = WorkbookFiles.office(
            "<sheet name=\"S\" sheetId=\"1\" r:id=\"rId1\"/>", List.of(rows), List.of()
        );
        WorkbookCells cells = WorkbookCells.read(root.resolve(WorkbookFiles.written(root, XLSX, bytes)));
        assertEquals("first second third", cells.text());
        assertEquals(
            List.of("1:1", "3:1", "3:2"),
            CellSpans.of(cells).stream().map(span -> span.cell().rows().first() + ":" + span.cell().columns().first())
                .toList()
        );
        assertTrue(cells.carries(0, SheetAddress.read("sheet S, row 3").orElseThrow(), "second third"));
    }

    @Test
    void refusesATableOfMoreSharedStringsThanAWorkbookHoldsCells(@TempDir Path root) {
        Path file = root.resolve(WorkbookFiles.written(root, XLSX, HostileWorkbooks.emptyItems()));
        assertThrows(IOException.class, () -> WorkbookCells.read(file));
    }

    @Test
    @SneakyThrows
    void keepsARowPastTheGridInTheOrderOfItsSheet(@TempDir Path root) {
        String sheets
            = "<sheet name=\"A\" sheetId=\"1\" r:id=\"rId1\"/><sheet name=\"B\" sheetId=\"2\" r:id=\"rId2\"/>";
        String first = "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>A-one</t></is></c></row>"
            + "<row r=\"5000000\"><c r=\"A5000000\" t=\"inlineStr\"><is><t>A-far</t></is></c></row>";
        String second = "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>B-one</t></is></c>"
            + "<c r=\"B1\" t=\"inlineStr\"><is><t>B-two</t></is></c></row>";
        byte[] bytes = WorkbookFiles.office(sheets, List.of(first, second), List.of());
        WorkbookCells cells = WorkbookCells.read(root.resolve(WorkbookFiles.written(root, XLSX, bytes)));
        assertEquals("A-one A-far B-one B-two", cells.text());
        assertEquals(SheetAddress.LAST_ROW + 1, CellSpans.of(cells).get(1).cell().rows().first());
    }

    /*
     * The test runs under the default timeout of every test, which a reading opening the container
     * once for every part would pass many times over.
     */
    @Test
    @SneakyThrows
    void readsAWorkbookOfManyPartsOutOfOneOpeningOfTheContainer(@TempDir Path root) {
        WorkbookCells cells = WorkbookCells.read(
            root.resolve(WorkbookFiles.written(root, XLSX, HostileWorkbooks.manyParts()))
        );
        assertEquals(HostileWorkbooks.PARTS, cells.sheets().size());
        assertEquals(HostileWorkbooks.PARTS, cells.table().size());
        assertTrue(cells.text().endsWith("59999 60000"));
    }

    @Test
    void refusesAPartThatInflatesPastTheLargestPartRead(@TempDir Path root) {
        Path file = root.resolve(WorkbookFiles.written(root, XLSX, bombed()));
        IOException refused = assertThrows(IOException.class, () -> WorkbookCells.read(file));
        assertTrue(
            String.valueOf(refused.getMessage()).contains(
                "The parts read up to xl/worksheets/sheet1.xml hold more than 268435456 bytes together"
            ),
            refused.getMessage()
        );
    }

    @Test
    void refusesOneTextLongerThanTheCharacterLimitBeforeHoldingItWhole(@TempDir Path root) {
        String row = "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>%s</t></is></c></row>"
            .formatted("a".repeat(Math.toIntExact(CellBudget.CHARACTERS + 1)));
        byte[] bytes = WorkbookFiles.office("<sheet name=\"S\" sheetId=\"1\" r:id=\"rId1\"/>", List.of(row), List.of());
        Path file = root.resolve(WorkbookFiles.written(root, XLSX, bytes));
        assertThrows(IOException.class, () -> WorkbookCells.read(file));
    }

    /*
     * A workbook whose one worksheet inflates to a mebibyte more than the largest part read, of rows
     * holding nothing, written a mebibyte at a time so the test holds only one of them.
     */
    @SneakyThrows
    private static byte[] bombed() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream container = new ZipOutputStream(bytes)) {
            put(
                container, "xl/workbook.xml",
                "<workbook xmlns=\"%s\" xmlns:r=\"%s\"><sheets><sheet name=\"S\" sheetId=\"1\" r:id=\"rId1\"/>"
                    .formatted(MAIN, RELATIONSHIPS) + "</sheets></workbook>"
            );
            put(
                container, "xl/_rels/workbook.xml.rels",
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"%s/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                        .formatted(RELATIONSHIPS)
                    + "</Relationships>"
            );
            container.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            container.write("<worksheet xmlns=\"%s\"><sheetData>".formatted(MAIN).getBytes(StandardCharsets.UTF_8));
            byte[] chunk = ROW.repeat(MEBIBYTE / ROW.length()).getBytes(StandardCharsets.US_ASCII);
            for (long inflated = 0; inflated <= BoundedInput.LARGEST; inflated += chunk.length) {
                container.write(chunk);
            }
            container.closeEntry();
        }
        return bytes.toByteArray();
    }

    @SneakyThrows
    private static void put(ZipOutputStream container, String name, String text) {
        container.putNextEntry(new ZipEntry(name));
        container.write(text.getBytes(StandardCharsets.UTF_8));
        container.closeEntry();
    }
}
