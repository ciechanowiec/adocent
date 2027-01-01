package eu.ciechanowiec.adocent.convert.docx.box;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The label and the title that open a box are set apart from its text and kept with it.
 */
class BoxOpeningTest {

    private static final BoxLook LABELLED = BoxLook.admonition("warning", true).orElseThrow();

    private static final BoxLook PLAIN = new BoxLook(Optional.empty(), "C0C0C0", false, false);

    private static final String TEXT
        = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:t>Text.</w:t></w:r></w:p>";

    private static final String CAPTION = "<w:p><w:pPr><w:pStyle w:val=\"Caption\" /></w:pPr>"
        + "<w:r><w:t>Title.</w:t></w:r></w:p>";

    private static final String KEPT_CAPTION = "<w:p><w:pPr><w:pStyle w:val=\"Caption\" /><w:keepNext /></w:pPr>"
        + "<w:r><w:t>Title.</w:t></w:r></w:p>";

    @Test
    void colorsAndKeepsALabelThatDeclaresNothingForItself() {
        String label = "<w:p><w:r><w:t>Warning</w:t></w:r></w:p>";
        assertEquals(
            "<w:p><w:pPr><w:keepNext /></w:pPr><w:r><w:rPr><w:color w:val=\"BF6900\" /></w:rPr>"
                + "<w:t>Warning</w:t></w:r></w:p>" + TEXT,
            new BoxOpening(LABELLED).applied(label + TEXT)
        );
    }

    @Test
    void colorsEveryRunOfALabelAfterItsWeightAndKeepsItOnce() {
        String label = "<w:p><w:pPr><w:keepNext /></w:pPr><w:r><w:rPr><w:b /></w:rPr><w:t>Read </w:t></w:r>"
            + "<w:r><w:rPr><w:b /></w:rPr><w:t>me</w:t></w:r></w:p>";
        assertEquals(
            "<w:p><w:pPr><w:keepNext /></w:pPr><w:r><w:rPr><w:b /><w:color w:val=\"BF6900\" /></w:rPr>"
                + "<w:t>Read </w:t></w:r><w:r><w:rPr><w:b /><w:color w:val=\"BF6900\" /></w:rPr><w:t>me</w:t></w:r>"
                + "</w:p>\n" + KEPT_CAPTION + TEXT,
            new BoxOpening(LABELLED).applied(label + "\n" + CAPTION + TEXT)
        );
    }

    @Test
    void keepsATitleOpeningAnUnlabelledBoxPastTheBookmarksOfItsIdentity() {
        String identity = "<w:bookmarkStart w:id=\"1\" w:name=\"gate\" />";
        assertEquals(identity + KEPT_CAPTION + TEXT, new BoxOpening(PLAIN).applied(identity + CAPTION + TEXT));
    }

    @Test
    void leavesABoxOpeningWithTextOrATableOrNothingAsItIs() {
        String table = "<w:tbl><w:tr><w:tc>" + CAPTION + "</w:tc></w:tr></w:tbl>";
        assertEquals(TEXT + CAPTION, new BoxOpening(PLAIN).applied(TEXT + CAPTION));
        assertEquals(table, new BoxOpening(PLAIN).applied(table));
        assertEquals(table, new BoxOpening(LABELLED).applied(table));
        assertEquals("", new BoxOpening(LABELLED).applied(""));
    }

    @Test
    void keepsATitlePastWhiteSpaceOfAnyLength() {
        String space = " ".repeat(100_000) + "<w:bookmarkEnd w:id=\"1\" />";
        assertEquals(space + KEPT_CAPTION + TEXT, new BoxOpening(PLAIN).applied(space + CAPTION + TEXT));
        assertEquals(space + "x" + CAPTION, new BoxOpening(PLAIN).applied(space + "x" + CAPTION));
    }
}
