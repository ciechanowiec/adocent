package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Cells are placed on the grid of their table, spanning the rows and columns they ask for as far as
 * the grid gives them room.
 */
class RowPlacementTest {

    private static final Pattern PROPERTY = Pattern.compile("<w:(\\w+) w:val=\"(\\w+)\" />");

    private static final Pattern TEXT = Pattern.compile("<w:t xml:space=\"preserve\">([^<]*)</w:t>");

    private static final String LAST = ":c";

    private static final String COLUMNS = "<tgroup cols=\"3\"><colspec colname=\"a\"/><colspec colname=\"b\"/>"
        + "<colspec colname=\"c\"/><tbody>";

    @Test
    void spansTheColumnsBetweenTheNamedStartAndEnd(@TempDir Path root) {
        assertEquals(
            List.of(List.of("gridSpan=2:ab", LAST)),
            rows(root, "<row><entry namest=\"a\" nameend=\"b\">ab</entry><entry>c</entry></row>")
        );
    }

    @Test
    void mergesACellWithTheRowsBelowItThatItSpans(@TempDir Path root) {
        assertEquals(
            List.of(
                List.of("vMerge=restart:tall", ":b", LAST), List.of("gridSpan=1 vMerge=continue:", ":e", ":f"),
                List.of("gridSpan=1 vMerge=continue:", ":h", ":i"), List.of(":j", ":k", ":l")
            ),
            rows(
                root, "<row><entry morerows=\"2\">tall</entry><entry>b</entry><entry>c</entry></row>"
                    + "<row><entry>e</entry><entry>f</entry></row><row><entry>h</entry><entry>i</entry></row>"
                    + "<row><entry>j</entry><entry>k</entry><entry>l</entry></row>"
            )
        );
    }

    @Test
    void continuesACellSpanningRowsAndColumnsOnceInTheColumnItStartsAt(@TempDir Path root) {
        assertEquals(
            List.of(List.of("gridSpan=2 vMerge=restart:wide", LAST), List.of("gridSpan=2 vMerge=continue:", ":f")),
            rows(
                root, "<row><entry namest=\"a\" nameend=\"b\" morerows=\"1\">wide</entry><entry>c</entry></row>"
                    + "<row><entry>f</entry></row>"
            )
        );
    }

    @Test
    void spansNoMoreRowsThanTheSectionHasLeft(@TempDir Path root) {
        assertEquals(
            List.of(List.of(":a", "vMerge=restart:b", LAST), List.of(":d", "gridSpan=1 vMerge=continue:", ":f")),
            rows(
                root, "<row><entry>a</entry><entry morerows=\"9\">b</entry><entry>c</entry></row>"
                    + "<row><entry>d</entry><entry>f</entry></row>"
            )
        );
        assertEquals(
            List.of(List.of(":a", ":b", LAST)), rows(
                root, "<row><entry morerows=\"1\">a</entry><entry>b</entry>"
                    + "<entry>c</entry></row>"
            )
        );
    }

    @Test
    void spansNoFurtherThanTheFirstColumnStillCovered(@TempDir Path root) {
        assertEquals(
            List.of(List.of(":a", "vMerge=restart:b", LAST), List.of(":wide", "gridSpan=1 vMerge=continue:", ":f")),
            rows(
                root, "<row><entry>a</entry><entry morerows=\"1\">b</entry><entry>c</entry></row>"
                    + "<row><entry namest=\"a\" nameend=\"c\">wide</entry><entry>f</entry></row>"
            )
        );
    }

    @Test
    void fillsAShortRowWithEmptyCellsAndLeavesOutTheCellsBeyondTheColumns(@TempDir Path root) {
        assertEquals(
            List.of(List.of(":a", ":", ":"), List.of(":b", LAST, ":d")),
            rows(
                root, "<row><entry>a</entry></row><row><entry>b</entry><entry>c</entry><entry>d</entry>"
                    + "<entry>beyond</entry></row>"
            )
        );
    }

    @Test
    void readsASpanNamingNoColumnOrNoWholeNumberAsNoSpan(@TempDir Path root) {
        assertEquals(
            List.of(List.of(":a", ":b", LAST)),
            rows(
                root, "<row><entry namest=\"a\" nameend=\"z\">a</entry><entry namest=\"c\" nameend=\"a\""
                    + " morerows=\"x\">b</entry><entry namest=\"b\">c</entry></row>"
            )
        );
    }

    @Test
    void placesTheHeaderRowsApartFromTheBodyRows(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<informaltable><tgroup cols=\"1\"><thead><row><entry morerows=\"1\">h</entry></row></thead>"
                + "<tbody><row><entry>b</entry></row></tbody></tgroup></informaltable>"
        ).body();
        assertFalse(body.contains("vMerge"), body);
        assertTrue(body.contains(">b</w:t>"), body);
    }

    /*
     * Each row of a table of three columns holding the given rows, each cell as its properties and
     * its first text.
     */
    private static List<List<String>> rows(Path root, String rows) {
        String markup = "<informaltable>" + COLUMNS + rows + "</tbody></tgroup></informaltable>";
        String table = WrittenDocx.article(root, markup).body().strip();
        return Stream.of(table.split("<w:tr>", -1)).skip(1).map(RowPlacementTest::cells).toList();
    }

    private static List<String> cells(String row) {
        return Stream.of(row.split("<w:tc>", -1)).skip(1).map(cell -> properties(cell) + ":" + text(cell)).toList();
    }

    private static String properties(String cell) {
        String properties = cell.startsWith("<w:tcPr />") ? "" : cell.substring(0, cell.indexOf("</w:tcPr>"));
        return PROPERTY.matcher(properties).results().map(property -> property.group(1) + "=" + property.group(2))
            .collect(Collectors.joining(" "));
    }

    private static String text(String cell) {
        Matcher matcher = TEXT.matcher(cell);
        return matcher.find() ? matcher.group(1) : "";
    }
}
