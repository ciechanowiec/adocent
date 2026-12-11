package eu.ciechanowiec.adocent.rule.source.locator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Only the exact line forms, alone or after the archived file's own name, are read as line addresses.
 */
class LineAddressTest {

    private static final List<String> FILES = List.of(".adocent/resources/sources/service.py", "service.py");

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "line 4|4|4", "lines 4-5|4|5", "wiersz 4|4|4", "wiersze 4-5|4|5", "service.py, line 4|4|4",
            "service.py, lines 2-9|2|9", ".adocent/resources/sources/service.py, wiersze 1-3|1|3", "line 0|0|0",
            "lines 5-3|5|3", "line 007|7|7"
        }
    )
    void readsTheExactLineFormsAloneOrAfterTheArchivedName(String written, int first, int last) {
        assertEquals(Optional.of(new LineAddress(first, last)), LineAddress.read(written, FILES));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Line 4", "LINE 4", "l. 4", "L4", "ll. 4-5", "lines 4 to 5", "lines 4 - 5", "line  4", "line 4, 5",
            "line -4", "line four", "linia 4", "wierszu 4", "wiersza 4", "service.py:4", "other.py, line 4",
            "Service.py, line 4", "sources/service.py, line 4", "`service.py`, line 4", "page 4", "section 4",
            "line 4 of service.py", "service.py line 4", "service.py,line 4", "line\n4"
        }
    )
    void leavesEveryOtherLocatorUnread(String written) {
        assertEquals(Optional.empty(), LineAddress.read(written, FILES));
    }

    @Test
    void readsANumberTooLongForAnyFileAsPastTheEndOfEveryFile() {
        LineAddress address = LineAddress.read("line 99999999999999999999", FILES).orElseThrow();
        assertEquals(Integer.MAX_VALUE, address.first());
        assertFalse(address.within(Integer.MAX_VALUE - 1));
    }

    @Test
    void acceptsOnlyForwardAddressesWithinTheFile() {
        assertTrue(new LineAddress(1, 3).within(3));
        assertTrue(new LineAddress(2, 2).within(3));
        assertFalse(new LineAddress(0, 1).within(3));
        assertFalse(new LineAddress(3, 2).within(3));
        assertFalse(new LineAddress(3, 4).within(3));
    }

    @Test
    void namesOneLineAndARangeTheWayALocatorWritesThem() {
        assertEquals("line 4", new LineAddress(4, 4).described().in(Language.ENGLISH));
        assertEquals("lines 4-5", new LineAddress(4, 5).described().in(Language.ENGLISH));
        assertEquals("wiersz 4", new LineAddress(4, 4).described().in(Language.POLISH));
        assertEquals("wiersze 4-5", new LineAddress(4, 5).described().in(Language.POLISH));
    }
}
