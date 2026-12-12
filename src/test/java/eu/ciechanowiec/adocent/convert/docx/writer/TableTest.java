package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tables are written with their captions, styles, header rows and cells in the shape the corrections
 * find them in.
 */
class TableTest {

    private static final String LOOK = "<w:tblLook w:firstRow=\"0\" w:lastRow=\"0\" w:firstColumn=\"0\""
        + " w:lastColumn=\"0\" w:noHBand=\"0\" w:noVBand=\"0\" w:val=\"0000\" />";

    private static final String AUTO = "<w:tblW w:type=\"auto\" w:w=\"0\" />";

    private static final String CELL = "<w:tc><w:tcPr />";

    private static final String COMPACT = "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /></w:pPr>";

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    private static final String ONE = "<tgroup cols=\"1\"><tbody><row><entry>a</entry></row></tbody></tgroup>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    @Test
    void writesAHorizontalListAsAFixedTableInTheStyleItNames(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, """
                <simpara>Before.</simpara>
                <informaltable tabstyle="horizontal" frame="none" colsep="0" rowsep="0">
                <tgroup cols="2">
                <colspec colwidth="15*"/>
                <colspec colwidth="85*"/>
                <tbody valign="top">
                <row>
                <entry>
                <simpara>Ordinary</simpara>
                </entry>
                <entry>
                <simpara>Plain definition</simpara>
                </entry>
                </row>
                </tbody>
                </tgroup>
                </informaltable>\
                """
        ).body();
        assertEquals(
            "<w:tbl><w:tblPr><w:tblStyle w:val=\"horizontal\" /><w:tblW w:type=\"pct\" w:w=\"5000\" />"
                + "<w:tblLayout w:type=\"fixed\" />" + LOOK + "</w:tblPr><w:tblGrid><w:gridCol w:w=\"1188\" />"
                + "<w:gridCol w:w=\"6732\" /></w:tblGrid><w:tr>" + CELL + FIRST + text("Ordinary") + "</w:p></w:tc>"
                + CELL + BODY + text("Plain definition") + "</w:p></w:tc></w:tr></w:tbl>",
            lines(body).get(1)
        );
    }

    @Test
    void setsATableThatNamesNoStyleInTheTableStyle(@TempDir Path root) {
        String table = table(
            root, "<informaltable frame=\"all\" role=\"wide\" pgwide=\"1\" orient=\"land\"><tgroup cols=\"1\">"
                + "<tbody><row><entry>a</entry></row></tbody></tgroup></informaltable>"
        );
        assertTrue(table.startsWith("<w:tbl><w:tblPr><w:tblStyle w:val=\"Table\" />" + AUTO + LOOK), table);
    }

    @Test
    void writesTheCaptionOfATableBeforeItAndCarriesItsTextAsTheDescription(@TempDir Path root) {
        List<String> lines = lines(
            WrittenDocx.article(
                root, "<table><title> The <emphasis>\"best\"</emphasis> one </title>" + ONE + "</table>"
            ).body()
        );
        assertEquals(
            "<w:p><w:pPr><w:pStyle w:val=\"TableCaption\" /></w:pPr>" + text("The") + text(" ")
                + "<w:r><w:rPr><w:i /><w:iCs /></w:rPr><w:t xml:space=\"preserve\">&quot;best&quot;</w:t></w:r>"
                + text(" ") + text("one") + "</w:p>",
            lines.getFirst()
        );
        assertTrue(lines.get(1).contains(LOOK + "<w:tblCaption w:val=\"The &quot;best&quot; one\" /></w:tblPr>"));
    }

    @Test
    void writesNoCaptionForATableWhoseTitleHoldsNothing(@TempDir Path root) {
        List<String> lines = lines(
            WrittenDocx.article(root, "<table><title> </title>" + ONE + "</table>").body()
        );
        assertEquals(1, lines.size());
        assertFalse(lines.getFirst().contains("tblCaption"), lines.getFirst());
    }

    @Test
    void writesATableWithAnIdentifierInsideItsBookmarkAroundItsCaption(@TempDir Path root) {
        List<String> lines = lines(
            WrittenDocx.article(root, "<table xml:id=\"t\"><title>T</title>" + ONE + "</table>")
                .body()
        );
        assertEquals(4, lines.size());
        assertEquals("<w:bookmarkStart w:id=\"49\" w:name=\"t\" />", lines.getFirst());
        assertTrue(lines.get(1).contains("TableCaption"), lines.get(1));
        assertTrue(lines.get(2).startsWith("<w:tbl>"), lines.get(2));
        assertEquals("<w:bookmarkEnd w:id=\"49\" />", lines.get(3));
    }

    @Test
    void marksEveryHeaderRowAsRepeatedAndTheTableAsHeaded(@TempDir Path root) {
        String table = table(
            root, "<informaltable><tgroup cols=\"1\"><thead><row><entry>H</entry></row><row><entry>I</entry></row>"
                + "</thead><tbody><row><entry>b</entry></row></tbody></tgroup></informaltable>"
        );
        String header = "<w:tr><w:trPr><w:tblHeader w:val=\"on\" /></w:trPr>";
        assertTrue(table.contains("<w:tblLook w:firstRow=\"1\" w:lastRow=\"0\""), table);
        assertTrue(table.contains("w:noVBand=\"0\" w:val=\"0020\" />"), table);
        assertTrue(
            table.contains(
                header + CELL + COMPACT + text("H") + "</w:p></w:tc></w:tr>" + header + CELL + COMPACT + text("I")
                    + "</w:p></w:tc></w:tr><w:tr>" + CELL
            ),
            table
        );
    }

    @Test
    void leavesOutTheFootOfATable(@TempDir Path root) {
        String table = table(
            root, "<informaltable><tgroup cols=\"1\"><tbody><row><entry>b</entry></row></tbody>"
                + "<tfoot><row><entry>foot</entry></row></tfoot></tgroup></informaltable>"
        );
        assertFalse(table.contains("foot"), table);
    }

    @Test
    void alignsTheTextOfACellByTheCellOrElseByItsColumn(@TempDir Path root) {
        String table = table(
            root, "<informaltable><tgroup cols=\"3\"><colspec colname=\"a\" align=\"center\"/><colspec colname=\"b\"/>"
                + "<colspec colname=\"c\" align=\"right\"/><tbody><row><entry align=\"left\">x</entry>"
                + "<entry align=\"justify\"><simpara>y</simpara></entry><entry align=\"char\">z</entry></row>"
                + "</tbody></tgroup></informaltable>"
        );
        assertTrue(
            table.contains(
                "<w:tr>" + CELL + "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /><w:jc w:val=\"left\" /></w:pPr>"
                    + text("x") + "</w:p></w:tc>" + CELL + BODY + text("y") + "</w:p></w:tc>" + CELL
                    + "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /><w:jc w:val=\"right\" /></w:pPr>" + text("z")
            ),
            table
        );
    }

    @Test
    void writesAnAlignedParagraphOfACellWithoutABodyTextStyle(@TempDir Path root) {
        String table = table(root, group("<entry align=\"center\"><simpara>p</simpara></entry>"));
        assertTrue(table.contains(CELL + "<w:p><w:pPr><w:jc w:val=\"center\" /></w:pPr>" + text("p")), table);
    }

    @Test
    void opensAPassageWhereATableStarts(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><informaltable><tgroup cols=\"2\"><tbody><row><entry><simpara>b</simpara>"
                + "</entry><entry><simpara>c</simpara></entry></row></tbody></tgroup></informaltable>"
                + "<simpara>d</simpara>"
        ).body();
        List<String> lines = lines(body);
        assertTrue(lines.get(1).contains(CELL + FIRST + text("b") + "</w:p></w:tc>" + CELL + BODY), lines.get(1));
        assertEquals(BODY + text("d") + "</w:p>", lines.get(2));
    }

    @Test
    void writesAnEmptyCellAsACompactParagraphThatLeavesThePassageOpen(@TempDir Path root) {
        List<String> lines = lines(
            WrittenDocx.article(root, "<simpara>a</simpara>" + group("<entry> </entry>") + "<simpara>b</simpara>")
                .body()
        );
        assertTrue(lines.get(1).contains(CELL + COMPACT + "</w:p></w:tc>"), lines.get(1));
        assertEquals(FIRST + text("b") + "</w:p>", lines.get(2));
    }

    @Test
    void separatesTwoTablesThatMeetWithAnEmptyParagraph(@TempDir Path root) {
        List<String> lines = lines(
            WrittenDocx.article(
                root, group("<entry>a</entry>") + "<?asciidoc-pagebreak?>" + group("<entry>b</entry>")
                    + "<simpara>c</simpara>" + group("<entry>d</entry>")
            ).body()
        );
        assertEquals(5, lines.size());
        assertEquals("<w:p />", lines.get(1));
        assertTrue(lines.get(3).startsWith(BODY), lines.get(3));
    }

    @Test
    void carriesTheTextOfACaptionAndCellsAsTheTextOfTheTable(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<info><abstract><table><title>Cap</title><tgroup cols=\"2\"><colspec colname=\"a\"/>"
                + "<colspec colname=\"b\"/><tbody><row><entry namest=\"a\" nameend=\"b\" morerows=\"1\">x</entry></row>"
                + "<row/><row><entry>y</entry><entry>z</entry></row></tbody></tgroup></table></abstract></info>"
        );
        String custom = written.text("docProps/custom.xml");
        assertTrue(custom.contains("name=\"abstract\"><vt:lpwstr>Capxyz</vt:lpwstr>"), custom);
    }

    /*
     * A table of one column holding the given cells in one row.
     */
    private static String group(String cells) {
        return "<informaltable><tgroup cols=\"1\"><tbody><row>" + cells + "</row></tbody></tgroup></informaltable>";
    }

    private static String table(Path root, String markup) {
        return lines(WrittenDocx.article(root, markup).body()).stream().filter(line -> line.startsWith("<w:tbl>"))
            .findFirst().orElseThrow();
    }

    private static List<String> lines(String body) {
        return body.lines().map(String::strip).toList();
    }

    private static String text(String text) {
        return "<w:r><w:t xml:space=\"preserve\">" + text + "</w:t></w:r>";
    }
}
