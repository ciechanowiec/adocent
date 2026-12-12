package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What the body corrections answer where a document gives them nothing to work on.
 *
 * <p>The fixture shows one picture, names one author with one address, and speaks in every run it
 * writes. The corrections are written to leave everything else alone, and that promise is what is
 * checked here: a picture already narrower than the room it is given, a picture on a paragraph
 * indented off the page, a byline already separated, a byline with no address in it, and a run that
 * carries a space and no word.
 */
class DocumentPartTest {

    private static final int ROOM = 5_731_510;

    private static final long DRAWN = 1_000_000L;

    private static final long HALVED = 500_000L;

    private static final long CELL_DRAWN = 2_311_400L;

    private static final long CELL_HALVED = 1_155_700L;

    private static final String BYLINE
        = "<w:p><w:pPr><w:pStyle w:val=\"Author\" /></w:pPr><w:r><w:t>%s</w:t></w:r></w:p>";

    private static String drawing(String properties, long width, long height) {
        return "<w:p>" + properties + "<w:r><w:drawing><wp:inline>"
            + "<wp:extent cx=\"" + width + "\" cy=\"" + height + "\" />"
            + "<a:graphic><a:ext cx=\"" + width + "\" cy=\"" + height + "\" /></a:graphic>"
            + "</wp:inline></w:drawing></w:r></w:p>";
    }

    private static String resized(String paragraph) {
        return new ResizedImages(NumberingLevels.in("")).applied(paragraph);
    }

    private static String byline(String text) {
        return BYLINE.replace("%s", text);
    }

    @Test
    void resizesNoParagraphThatShowsNoPicture() {
        String prose = "<w:p><w:r><w:t>Prose</w:t></w:r></w:p>";
        assertEquals(prose, resized(prose));
    }

    @Test
    void resizesNoPictureAlreadyNarrowerThanTheRoomItIsGiven() {
        String narrow = drawing("", DRAWN, HALVED);
        assertEquals(narrow, resized(narrow));
    }

    @Test
    void resizesNoPictureOnAParagraphIndentedOffThePage() {
        String pushed = drawing("<w:pPr><w:ind w:left=\"9026\" /></w:pPr>", 2L * ROOM, DRAWN);
        assertEquals(pushed, resized(pushed));
    }

    @Test
    void narrowsAPictureToTheRoomItIsGivenAndKeepsItsProportions() {
        assertEquals(
            drawing("", ROOM, HALVED), resized(drawing("", 2L * ROOM, DRAWN))
        );
    }

    @Test
    void fitsAPictureInsideThePaddingOfAnExampleCell() {
        String opening = "<w:tbl><w:tblPr><w:tblCellMar><w:left w:w=\"180\" w:type=\"dxa\" />"
            + "<w:right w:w=\"180\" w:type=\"dxa\" /></w:tblCellMar></w:tblPr><w:tr><w:tc>"
            + "<w:tcPr><w:tcW w:w=\"4000\" w:type=\"dxa\" /></w:tcPr>";
        String closing = "</w:tc></w:tr></w:tbl>";
        assertEquals(
            opening + drawing("", CELL_DRAWN, CELL_HALVED) + closing,
            resized(opening + drawing("", 2L * ROOM, ROOM) + closing)
        );
    }

    @Test
    void separatesTheAddressOfAnAuthorFromTheNameBeforeIt() {
        assertEquals(
            byline("Herman Ciechanowiec | herman@example.com"),
            new SeparatedAuthorEmail().applied(byline("Herman Ciechanowiec herman@example.com"))
        );
    }

    @Test
    void separatesNeitherAnAuthorAlreadySeparatedNorOneWithNoAddress() {
        assertEquals(
            List.of(byline("Herman | herman@example.com"), byline("Herman Ciechanowiec")),
            List.of(
                new SeparatedAuthorEmail().applied(byline("Herman | herman@example.com")),
                new SeparatedAuthorEmail().applied(byline("Herman Ciechanowiec"))
            )
        );
    }

    @Test
    void hearsAWordInARunThatCarriesOneAndNoneInARunThatCarriesASpace() {
        assertEquals(
            List.of(true, false),
            List.of(
                WordRun.speaks("<w:r><w:t>Word</w:t></w:r>"),
                WordRun.speaks("<w:r><w:t xml:space=\"preserve\"> </w:t></w:r>")
            )
        );
    }

    @Test
    void pinsThePageOfASectionWhetherOrNotItDeclaresOneAlready() {
        String page = "<w:pgSz w:w=\"11906\" w:h=\"16838\" />";
        String edges = "<w:pgMar w:top=\"1440\" w:right=\"1440\" w:bottom=\"1440\" w:left=\"1440\""
            + " w:header=\"720\" w:footer=\"720\" w:gutter=\"0\" />";
        String bare = "<w:sectPr><w:cols w:space=\"708\" /></w:sectPr>";
        String letter = "<w:sectPr><w:pgSz w:w=\"12240\" w:h=\"15840\" />"
            + "<w:pgMar w:top=\"720\" /><w:cols w:space=\"708\" /></w:sectPr>";
        assertEquals(
            List.of(
                bare.replace("</w:sectPr>", page + edges + "</w:sectPr>"),
                "<w:sectPr>" + page + edges + "<w:cols w:space=\"708\" /></w:sectPr>"
            ),
            List.of(new A4Section().applied(bare), new A4Section().applied(letter))
        );
    }
}
