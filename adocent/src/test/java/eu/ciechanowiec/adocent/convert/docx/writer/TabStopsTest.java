package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/**
 * Tabs of a source are expanded to the next stop of their line.
 */
class TabStopsTest {

    private static final String FACE = Character.toString(0x1F600);

    @Test
    void expandsATabToTheNextStopOfFourColumns() {
        assertEquals("    ab  abc x", TabStops.expanded("\tab\tabc\tx"));
    }

    @Test
    void countsTheColumnsOfEveryLineFromItsStart() {
        assertEquals("abc \n    x", TabStops.expanded("abc\t\n\tx"));
    }

    @Test
    void countsACharacterOutsideTheBasicPlaneAsOneColumn() {
        assertEquals(FACE + "   x", TabStops.expanded(FACE + "\tx"));
    }

    @Test
    void leavesASourceWithoutTabsAsItIs() {
        String source = "no tabs";
        assertSame(source, TabStops.expanded(source));
    }
}
