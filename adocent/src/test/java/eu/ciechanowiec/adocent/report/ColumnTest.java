package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/*
 * What a column answers with is the filler that follows an entry rather than the padded entry itself,
 * because an entry is written with color and a color reaches a reader as characters of no width.
 */
class ColumnTest {

    @Test
    void separatesTheWidestEntryFromTheNextColumn() {
        Column column = Column.of(Stream.of("58:1", "1616:984"));
        assertEquals("  ", column.filler("1616:984"));
        assertEquals("      ", column.filler("58:1"));
    }

    @Test
    void measuresAColumnAgainstTheOneThingItHolds() {
        assertEquals("  ", Column.of("warning").filler("warning"));
        assertEquals("    ", Column.of("warning").filler("error"));
    }

    @Test
    void takesUpTheWholeColumnOnALineThatSkipsIt() {
        assertEquals(Column.of("warning").skipped().length(), "warning".length() + 2);
    }

    @Test
    void answersForAColumnHoldingNothingAtAll() {
        assertEquals("  ", Column.of(Stream.of()).filler(""));
    }

    @Test
    void answersWithNoFillerForAnEntryWiderThanTheColumn() {
        assertEquals("", Column.of("a").filler("far wider than the column"));
    }
}
