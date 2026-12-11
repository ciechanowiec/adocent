package eu.ciechanowiec.adocent.rule.source.workbook;

import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * One small price list written in both workbook formats, with the same sheets, rows and cells.
 *
 * <p>The sheet {@code Prices} holds a header row in row 1. Row 2 holds a name, the price 59.8, a date and
 * a truth value, row 3 another name, row 4 the results of two formulas, and row 6 a sentence merged
 * over three columns. The sheet {@code Notes} holds two sentences and the same name again, the hidden
 * sheet {@code Archive} one sentence, and the sheet {@code Price list} the same name with another
 * price. The office copy stores each number as its literal, and the open copy as the text the writing
 * program showed for it.
 */
@UtilityClass
public final class PricedWorkbooks {

    /**
     * The sheets as the workbook lists them.
     */
    static final String SHEETS = "<sheet name=\"Prices\" sheetId=\"1\" r:id=\"rId1\"/>"
        + "<sheet name=\"Notes\" sheetId=\"2\" r:id=\"rId2\"/>"
        + "<sheet name=\"Archive\" sheetId=\"3\" state=\"hidden\" r:id=\"rId3\"/>"
        + "<sheet name=\"Price list\" sheetId=\"4\" r:id=\"rId4\"/>";

    private static final List<String> SHARED = List.of(
        "<t>Item</t>", "<t>Price</t>", "<t>Oak chair</t>", "<t>Prices include tax.</t>",
        "<t>Delivery is weekly.</t>", "<t>Returns are accepted within 30 days.</t>",
        "<t>Discontinued: walnut desk.</t>", "<t>Pine table</t>"
    );

    private static final List<String> OFFICE = List.of(
        "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"s\"><v>1</v></c></row>"
            + "<row r=\"2\"><c r=\"A2\" t=\"s\"><v>2</v></c><c r=\"B2\" s=\"1\" t=\"n\"><v>59.8</v></c>"
            + "<c r=\"C2\" s=\"2\"><v>46162</v></c><c r=\"D2\" t=\"b\"><v>1</v></c></row>"
            + "<row r=\"3\"><c r=\"A3\" t=\"s\"><v>7</v></c></row>"
            + "<row r=\"4\"><c r=\"A4\" t=\"str\"><f>A2&amp;\" in stock\"</f><v>Oak chair in stock</v></c>"
            + "<c r=\"B4\"><f>B2*2</f><v>119.6</v></c></row>"
            + "<row r=\"6\"><c r=\"A6\" t=\"s\"><v>3</v></c><c r=\"B6\"/><c r=\"C6\"/></row>",
        "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>4</v></c></row><row r=\"2\"><c r=\"A2\" t=\"s\"><v>2</v></c></row>"
            + "<row r=\"3\"><c r=\"A3\" t=\"s\"><v>5</v></c></row>",
        "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>6</v></c></row>",
        "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>2</v></c><c r=\"B1\"><v>61.5</v></c></row>"
    );

    private static final String OPEN = table(
        "Prices",
        row(text("Item") + text("Price"))
            + row(text("Oak chair") + shown("float", "59.80") + shown("date", "2026-05-20") + shown("boolean", "TRUE"))
            + row(text("Pine table"))
            + row(text("Oak chair in stock") + shown("float", "119.60"))
            + row("<table:table-cell/>")
            + row(
                "<table:table-cell office:value-type=\"string\" table:number-columns-spanned=\"3\">"
                    + "<text:p>Prices include tax.</text:p></table:table-cell>"
                    + "<table:covered-table-cell table:number-columns-repeated=\"2\"/>"
            )
            + "<table:table-row table:number-rows-repeated=\"2\"><table:table-cell "
            + "table:number-columns-repeated=\"2\" office:value-type=\"string\"><text:p>ditto</text:p>"
            + "</table:table-cell></table:table-row>"
    ) + table(
        "Notes",
        row(text("Delivery is weekly.")) + row(text("Oak chair")) + row(text("Returns are accepted within 30 days."))
    ) + table("Archive", row(text("Discontinued: walnut desk."))) + table(
        "Price list", row(text("Oak chair") + shown("float", "61.5"))
    );

    /**
     * Writes the office copy.
     *
     * @return the bytes of the workbook
     */
    public static byte[] office() {
        return WorkbookFiles.office(SHEETS, OFFICE, SHARED);
    }

    /**
     * Writes the open copy, in which rows 7 and 8 of {@code Prices} also repeat one row of two
     * repeated cells.
     *
     * @return the bytes of the workbook
     */
    public static byte[] open() {
        return WorkbookFiles.open(OPEN);
    }

    /**
     * Writes the copy of the format a suffix names.
     *
     * @param suffix {@code .ods} for the open copy, anything else for the office copy
     * @return the bytes of the workbook
     */
    public static byte[] of(String suffix) {
        return ".ods".equals(suffix) ? open() : office();
    }

    private static String table(String name, String rows) {
        return "<table:table table:name=\"%s\">%s</table:table>".formatted(name, rows);
    }

    private static String row(String cells) {
        return "<table:table-row>%s</table:table-row>".formatted(cells);
    }

    private static String text(String written) {
        return shown("string", written);
    }

    private static String shown(String type, String written) {
        return "<table:table-cell office:value-type=\"%s\"><text:p>%s</text:p></table:table-cell>".formatted(
            type, written
        );
    }
}
