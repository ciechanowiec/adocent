package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tables inside the cells of other tables are written the way a table is written anywhere, and change
 * what the cells around them hold after them.
 */
class NestedTableTest {

    private static final String CELL = "<w:tc><w:tcPr />";

    private static final String COMPACT = "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /></w:pPr>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    @Test
    void closesACellEndingWithATableWithAnEmptyParagraph(@TempDir Path root) {
        String table = table(
            root, group("<entry><simpara>a</simpara>" + group("<entry>b</entry>") + "</entry>")
                + group("<entry>" + group("<entry>c</entry>") + "<simpara>d</simpara></entry>")
        );
        assertTrue(table.contains("</w:tbl><w:p /></w:tc>"), table);
        assertFalse(table.contains("</w:tbl><w:p /><w:p>"), table);
    }

    @Test
    void alignsTheParagraphsOfANestedTableByTheirOwnCellBeforeTheCellAroundIt(@TempDir Path root) {
        String table = table(
            root, group(
                "<entry align=\"left\">" + group("<entry align=\"right\"><simpara>a</simpara></entry>") + "</entry>"
            )
        );
        assertTrue(table.contains("<w:p><w:pPr><w:jc w:val=\"right\" /><w:jc w:val=\"left\" /></w:pPr>"), table);
    }

    @Test
    void setsPlainTextAfterANestedTableAsBodyText(@TempDir Path root) {
        String table = table(
            root, "<informaltable><tgroup cols=\"1\"><tbody><row><entry>before</entry></row><row><entry>"
                + group("<entry>inner</entry>") + "</entry></row><row><entry>after</entry></row></tbody></tgroup>"
                + "</informaltable>"
        );
        assertTrue(table.contains(COMPACT + text("before")), table);
        assertTrue(table.contains(COMPACT + text("inner")), table);
        assertTrue(table.contains(BODY + text("after")), table);
    }

    @Test
    void setsTheCaptionOfATableInsideATableCompact(@TempDir Path root) {
        String table = table(
            root, group(
                "<entry><table><title>Inner</title><tgroup cols=\"1\"><tbody><row><entry>a</entry></row></tbody>"
                    + "</tgroup></table></entry>"
            )
        );
        assertTrue(table.contains(CELL + COMPACT + text("Inner") + "</w:p><w:tbl>"), table);
    }

    /*
     * A table of one column holding the given cells in one row.
     */
    private static String group(String cells) {
        return "<informaltable><tgroup cols=\"1\"><tbody><row>" + cells + "</row></tbody></tgroup></informaltable>";
    }

    private static String table(Path root, String markup) {
        return WrittenDocx.article(root, markup).body().lines().map(String::strip)
            .filter(line -> line.startsWith("<w:tbl>")).findFirst().orElseThrow();
    }

    private static String text(String text) {
        return "<w:r><w:t xml:space=\"preserve\">" + text + "</w:t></w:r>";
    }
}
