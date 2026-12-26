package eu.ciechanowiec.adocent.rule.source.workbook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A sheet address is read only from the exact English and Polish word forms that name a sheet and its
 * rows or cell, and every other locator is left unread.
 */
class SheetAddressTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "sheet Prices, row 2|Prices|2-2|1-16384",
            "sheet Prices, rows 2-4|Prices|2-4|1-16384",
            "sheet Prices, cell B7|Prices|7-7|2-2",
            "sheet Prices, wiersz 2|Prices|2-2|1-16384",
            "arkusz Prices, row 2|Prices|2-2|1-16384",
            "arkusz Prices, wiersz 2|Prices|2-2|1-16384",
            "arkusz Prices, wiersze 3-9|Prices|3-9|1-16384",
            "arkusz Prices, komórka XFD1048576|Prices|1048576-1048576|16384-16384",
            "sheet Price list, row 1|Price list|1-1|1-16384",
            "sheet Stock, 2026, row 5|Stock, 2026|5-5|1-16384",
            "sheet Bob's \"best\" list, row 1|Bob's \"best\" list|1-1|1-16384",
            "  sheet Notes, cell A1  |Notes|1-1|1-1"
        }
    )
    void readsTheWordFormsNamingASheetAndItsRowsOrCell(String locator, String sheet, String rows, String columns) {
        assertEquals(Optional.of(new SheetAddress(sheet, stretch(rows), stretch(columns))), SheetAddress.read(locator));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Prices!B7", "'Price list'!B7", "row 2", "sheet Prices", "Sheet Prices, row 2", "sheet Prices, Row 2",
            "sheet Prices, cell b7", "sheet Prices, row two",
            "prices.xlsx, sheet Prices, row 2x", "line 2", "sheet \"Prices\" row 2", "sheet Prices, rows 2 - 4",
            "sheet \"Prices\", row 2", "sheet 'Price list', row 1", "sheet `Prices`, row 2", "sheet  Prices, row 2",
            "sheet Prices , row 2", "arkusz \"Prices\", komórka A1", "sheet Prices\", cell A1", "sheet 'Prices, row 2"
        }
    )
    void leavesEveryOtherLocatorUnread(String locator) {
        assertEquals(Optional.empty(), SheetAddress.read(locator));
    }

    @ParameterizedTest
    @CsvSource({"A,1", "Z,26", "AA,27", "AZ,52", "XFD,16384", "XFE,16385", "ZZZZZZZZZZ,16385"})
    void numbersColumnsTheWaySheetsHeadThem(String letters, int column) {
        assertEquals(column, SheetAddress.column(letters));
    }

    @ParameterizedTest
    @CsvSource({"1,A", "26,Z", "27,AA", "52,AZ", "703,AAA", "16384,XFD"})
    void namesColumnsTheWaySheetsHeadThem(int column, String letters) {
        assertEquals(letters, SheetAddress.letters(column));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "sheet Prices, row 0", "sheet Prices, rows 4-2", "sheet Prices, row 1048577",
            "sheet Prices, cell XFE1", "sheet Prices, cell A0", "sheet Prices, row 99999999999999999999"
        }
    )
    void findsAddressesOutsideTheGrid(String locator) {
        assertFalse(SheetAddress.read(locator).orElseThrow().within());
    }

    @Test
    void tellsACellFromRows() {
        assertTrue(SheetAddress.read("sheet Prices, cell A1").orElseThrow().cell());
        assertFalse(SheetAddress.read("sheet Prices, rows 1-1").orElseThrow().cell());
        assertTrue(SheetAddress.read("sheet Prices, rows 1-1048576").orElseThrow().within());
    }

    private static GridStretch stretch(String written) {
        int dash = written.indexOf('-');
        return new GridStretch(
            Integer.parseInt(written.substring(0, dash)), Integer.parseInt(written.substring(dash + 1))
        );
    }
}
