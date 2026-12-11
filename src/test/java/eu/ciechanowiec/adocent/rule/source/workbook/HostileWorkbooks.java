package eu.ciechanowiec.adocent.rule.source.workbook;

import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * Workbooks small on disk and built to be large once read, in the shapes an independent review of
 * the workbook reading found (logs/source-workbook-2026-09-24/review-probes).
 */
@UtilityClass
public final class HostileWorkbooks {

    /**
     * The number of worksheet parts of {@link #manyParts()}.
     */
    static final int PARTS = 60_000;

    private static final String SHEET = "<sheet name=\"S\" sheetId=\"1\" r:id=\"rId1\"/>";

    private static final int ROWS = 500;

    private static final int FANOUT_ROWS = 600;

    private static final int FANOUT_COLUMNS = 10;

    private static final int WORDS = 20_000;

    private static final int SHEETS = 5_000;

    private static final int FILLED_ROWS = 21_000;

    private static final int FILLED_COLUMNS = 26;

    /**
     * Writes the shape of {@code fanout.xlsx}: one shared string of 100 000 characters named by 6 000
     * cells, which is 600 million characters once every cell holds its string.
     *
     * @return the bytes of the workbook
     */
    public static byte[] fanout() {
        String row = "<c t=\"s\"><v>0</v></c>".repeat(FANOUT_COLUMNS);
        String rows = IntStream.rangeClosed(1, FANOUT_ROWS)
            .mapToObj(index -> "<row r=\"%d\">%s</row>".formatted(index, row))
            .collect(Collectors.joining());
        return WorkbookFiles.office(SHEET, List.of(rows), List.of("<t>" + "word ".repeat(WORDS) + "</t>"));
    }

    /**
     * Writes the shape of {@code amplify.xlsx}: 5 000 sheets all naming one worksheet part of 5 000
     * cells, which is 25 million cells when the part is read once for every sheet naming it.
     *
     * @return the bytes of the workbook
     */
    static byte[] amplified() {
        String cells = IntStream.rangeClosed(1, ROWS)
            .mapToObj(
                row -> "<row r=\"%d\">%s</row>".formatted(
                    row,
                    "ABCDEFGHIJ".chars()
                        .mapToObj(column -> "<c r=\"%c%d\"><v>%d</v></c>".formatted(column, row, row))
                        .collect(Collectors.joining())
                )
            ).collect(Collectors.joining());
        String sheets = IntStream.range(0, SHEETS)
            .mapToObj(index -> "<sheet name=\"S%d\" sheetId=\"%d\" r:id=\"rId1\"/>".formatted(index, index + 1))
            .collect(Collectors.joining());
        return WorkbookFiles.office(sheets, List.of(cells), List.of());
    }

    /**
     * Writes the shape of {@code styled-empties.xlsx}: a name and a price in row 1, and a fill over
     * A2:Z21000 that writes 546 000 cells holding nothing but a style.
     *
     * @return the bytes of the workbook
     */
    static byte[] styledEmpties() {
        String filled = IntStream.rangeClosed(2, FILLED_ROWS)
            .mapToObj(row -> "<row r=\"%d\">%s</row>".formatted(row, "<c s=\"1\"/>".repeat(FILLED_COLUMNS)))
            .collect(Collectors.joining());
        String first
            = "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>Oak chair</t></is></c><c r=\"B1\"><v>59.8</v></c></row>";
        return WorkbookFiles.office(SHEET, List.of(first + filled), List.of());
    }

    /**
     * Writes the shape of {@code m10-empty-items.xlsx}: a table of more empty shared strings than a
     * workbook holds cells, which takes a place for each however little each holds.
     *
     * @return the bytes of the workbook
     */
    static byte[] emptyItems() {
        return WorkbookFiles.office(SHEET, List.of(""), Collections.nCopies(Math.toIntExact(CellBudget.CELLS + 1), ""));
    }

    /**
     * Writes the shape of {@code m12-parts20k.xlsx} three times over: 60 000 sheets, each with a part
     * of its own holding one cell. A reading that opened the container once for every part would
     * read its directory of 60 000 entries 60 000 times, which takes minutes, where one opening takes
     * about a second.
     *
     * @return the bytes of the workbook
     */
    static byte[] manyParts() {
        String sheets = IntStream.rangeClosed(1, PARTS)
            .mapToObj(index -> "<sheet name=\"S%d\" sheetId=\"%d\" r:id=\"rId%d\"/>".formatted(index, index, index))
            .collect(Collectors.joining());
        List<String> worksheets = IntStream.rangeClosed(1, PARTS)
            .mapToObj("<row r=\"1\"><c r=\"A1\"><v>%d</v></c></row>"::formatted)
            .toList();
        return WorkbookFiles.office(sheets, worksheets, List.of());
    }

    /**
     * Writes a workbook of one row of more cells than a workbook is read into.
     *
     * @return the bytes of the workbook
     */
    static byte[] crowded() {
        String row = "<row r=\"1\">" + "<c><v>1</v></c>".repeat(Math.toIntExact(CellBudget.CELLS + 1)) + "</row>";
        return WorkbookFiles.office(SHEET, List.of(row), List.of());
    }
}
