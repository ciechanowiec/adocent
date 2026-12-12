package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tables are read with as many columns as they specify or hold, as wide as their specifications say,
 * and refused when they hold what the writer cannot convert.
 */
class TableReadingTest {

    private static final String ROW = "<tbody><row><entry>a</entry><entry>b</entry><entry>c</entry></row></tbody>";

    private static final String FIXED = "<w:tblLayout w:type=\"fixed\" />";

    @Test
    void sharesTheWidthOfTheTextByTheProportionsTheColumnsSpecify(@TempDir Path root) {
        String table = table(root, "", "<colspec colwidth=\"1*\"/><colspec colwidth=\"3*\"/>");
        assertTrue(table.contains("<w:tblW w:type=\"pct\" w:w=\"5000\" />" + FIXED), table);
        assertEquals("<w:gridCol w:w=\"1980\" /><w:gridCol w:w=\"5940\" />", grid(table));
    }

    @Test
    void givesEachColumnTheWholeTwipsItsShareComesTo(@TempDir Path root) {
        String table = table(
            root, "", "<colspec colwidth=\"33.3333*\"/><colspec colwidth=\"33.3333*\"/><colspec colwidth=\"33.3334*\"/>"
        );
        assertEquals("<w:gridCol w:w=\"2639\" /><w:gridCol w:w=\"2639\" /><w:gridCol w:w=\"2640\" />", grid(table));
    }

    @Test
    void readsAWidthByItsDigitsWhateverItsUnit(@TempDir Path root) {
        String table = table(root, "", "<colspec colwidth=\"0.5in\"/><colspec colwidth=\".5in\"/>");
        assertEquals("<w:gridCol w:w=\"3960\" /><w:gridCol w:w=\"3960\" />", grid(table));
        assertTrue(table.contains(FIXED), table);
    }

    @Test
    void dividesTheTextEvenlyWhenAnyColumnSpecifiesNoWidth(@TempDir Path root) {
        String table = table(root, "", "<colspec colwidth=\"1*\"/><colspec colwidth=\"5.*\"/><colspec/>");
        assertEquals(
            "<w:gridCol w:w=\"2640\" /><w:gridCol w:w=\"2640\" /><w:gridCol w:w=\"2640\" />", grid(table)
        );
        assertTrue(table.contains("<w:tblW w:type=\"auto\" w:w=\"0\" />"), table);
        assertFalse(table.contains(FIXED), table);
    }

    @Test
    void narrowsTheTableToTheWidthItsFirstFormattingInstructionGives(@TempDir Path root) {
        String narrowed = table(
            root, "<?dbhtml table-width=\"90%\"?><?dbfo table-width=\"33%\"?>",
            "<colspec colwidth=\"11*\"/><colspec colwidth=\"22*\"/>"
        );
        assertTrue(narrowed.contains("<w:tblW w:type=\"pct\" w:w=\"1650\" />"), narrowed);
        assertEquals("<w:gridCol w:w=\"871\" /><w:gridCol w:w=\"1742\" />", grid(narrowed));
        String kept = table(
            root, "<?dbfo keep-together=\"always\"?><?dbfo table-width=\"50%\"?>",
            "<colspec colwidth=\"1*\"/><colspec colwidth=\"1*\"/>"
        );
        assertTrue(kept.contains("<w:tblW w:type=\"pct\" w:w=\"5000\" />"), kept);
    }

    @Test
    void takesTheWholeTextWhenTheWidthOfATableIsNoNumber(@TempDir Path root) {
        String table = table(root, "<?dbfo table-width=\"wide\"?>", "<colspec colwidth=\"1*\"/>");
        assertTrue(table.contains("<w:tblW w:type=\"pct\" w:w=\"5000\" />"), table);
    }

    @Test
    void countsOneColumnForEachSpecification(@TempDir Path root) {
        assertEquals("<w:gridCol w:w=\"7920\" />", grid(table(root, "", "<colspec colname=\"a\"/>")));
    }

    @Test
    void countsTheColumnsOfAGroupWithoutSpecificationsByItsLongestRow(@TempDir Path root) {
        String table = table(
            root, "<informaltable><tgroup cols=\"1\"><thead><row><entry>1</entry><entry>2</entry><entry>3</entry>"
                + "<entry>4</entry></row></thead>" + ROW + "</tgroup></informaltable>"
        );
        assertEquals(4, grid(table).split("/>", -1).length - 1);
    }

    @Test
    void readsTheRowsStandingInAGroupWithoutABody(@TempDir Path root) {
        String table = table(
            root, "<informaltable><tgroup cols=\"1\"><row><entry>loose</entry></row></tgroup></informaltable>"
        );
        assertTrue(table.contains(">loose</w:t>"), table);
    }

    @Test
    void passesOverTheHintsForTheLayoutOfATable(@TempDir Path root) {
        String table = table(
            root, "<informaltable><?dbfo keep-together=\"auto\"?><tgroup cols=\"1\"><tbody><row><entry>a"
                + "<?dbfo bgcolor=\"red\"?></entry></row></tbody></tgroup></informaltable>"
        );
        assertTrue(table.contains(">a</w:t>"), table);
    }

    @Test
    void refusesATableWithoutAGroupOfColumns(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert a DocBook <informaltable> without a <tgroup>",
            refusal(root, "<informaltable><title>T</title></informaltable>")
        );
    }

    @Test
    void refusesAGroupWithoutColumns(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert a DocBook <tgroup> without columns",
            refusal(root, "<informaltable><tgroup cols=\"1\"><tbody><row/></tbody></tgroup></informaltable>")
        );
    }

    @Test
    void refusesWhatAPartOfATableCannotHold(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <caption> inside <table>",
            refusal(root, "<table><caption>C</caption></table>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <spanspec> inside <tgroup>",
            refusal(root, "<informaltable><tgroup cols=\"1\"><spanspec/></tgroup></informaltable>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <entry> inside <tbody>",
            refusal(root, "<informaltable><tgroup cols=\"1\"><tbody><entry/></tbody></tgroup></informaltable>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <entrytbl> inside <row>",
            refusal(
                root, "<informaltable><tgroup cols=\"1\"><tbody><row><entrytbl/></row></tbody></tgroup>"
                    + "</informaltable>"
            )
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook text \"loose\" inside <row>",
            refusal(root, "<informaltable><tgroup cols=\"1\"><tbody><row>loose</row></tbody></tgroup></informaltable>")
        );
    }

    /*
     * The table of three columns with the given instructions and column specifications.
     */
    private static String table(Path root, String instructions, String specifications) {
        return table(
            root, "<informaltable>" + instructions + "<tgroup cols=\"3\">" + specifications + ROW + "</tgroup>"
                + "</informaltable>"
        );
    }

    private static String table(Path root, String markup) {
        return WrittenDocx.article(root, markup).body().strip();
    }

    private static String grid(String table) {
        return table.substring(
            table.indexOf("<w:tblGrid>") + "<w:tblGrid>".length(), table.indexOf("</w:tblGrid>")
        );
    }

    private static String refusal(Path root, String markup) {
        return String.valueOf(
            assertThrows(FailedRunException.class, () -> WrittenDocx.article(root, markup)).getMessage()
        );
    }
}
