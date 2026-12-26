package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.numbering.NumberingPart;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Bulleted and numbered lists are written as paragraphs numbered by their items, each list under a
 * numbering of its own.
 */
class ListTest {

    private static final int UNMARKED = NumberingPart.UNMARKED;

    private static final int LIST = UNMARKED + 1;

    private static final int NESTED = LIST + 1;

    private static final int THIRD = NESTED + 1;

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    /*
     * The opening of a compact paragraph numbered by the first item of the list.
     */
    private static final String COMPACT = "<w:p><w:pPr><w:pStyle w:val=\"Compact\" />" + numbers(0, LIST) + "</w:pPr>";

    @Test
    void numbersTheFirstParagraphOfAnItemByItsListAndTheRestByTheListWithoutAMarker(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist numeration=\"arabic\"><listitem><simpara>one</simpara><simpara>more</simpara>"
                + "</listitem><listitem><simpara>two</simpara></listitem></orderedlist>"
        ).body();
        assertEquals(
            List.of(numbered(0, LIST) + "one", numbered(0, UNMARKED) + "more", numbered(0, LIST) + "two"), lines(body)
        );
    }

    @Test
    void numbersEveryListOnItsOwnOneLevelFurtherInThanTheItemItStandsIn(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<itemizedlist><listitem><simpara>a</simpara><orderedlist><listitem><simpara>b</simpara>"
                + "</listitem></orderedlist><simpara>c</simpara></listitem></itemizedlist>"
                + "<itemizedlist><listitem><simpara>d</simpara></listitem></itemizedlist>"
        ).body();
        assertEquals(
            List.of(
                numbered(0, LIST) + "a", numbered(1, NESTED) + "b", numbered(0, UNMARKED) + "c", numbered(0, THIRD)
                    + "d"
            ),
            lines(body)
        );
    }

    @Test
    void carriesTheMarkerOfAnItemByTheFirstParagraphOfTheBlockItOpensWith(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><blockquote><simpara>quoted</simpara></blockquote><simpara>after</simpara>"
                + "</listitem></orderedlist>"
        ).body();
        assertEquals(
            List.of(
                "<w:p><w:pPr><w:pStyle w:val=\"BlockText\" />" + numbers(0, LIST) + "</w:pPr>quoted",
                numbered(0, UNMARKED) + "after"
            ),
            lines(body)
        );
    }

    @Test
    void opensAnItemThatOpensWithAListWithAnEmptyCompactParagraphCarryingTheMarker(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><itemizedlist><listitem><simpara>inner</simpara></listitem></itemizedlist>"
                + "</listitem></orderedlist>"
        ).body();
        assertEquals(List.of(COMPACT, numbered(1, NESTED) + "inner"), lines(body));
    }

    @Test
    void opensNoEmptyParagraphForAnItemThatOpensWithABlockHoldingAList(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><informalexample><itemizedlist><listitem><simpara>inner</simpara></listitem>"
                + "</itemizedlist></informalexample></listitem></orderedlist>"
        ).body();
        assertEquals(List.of(numbered(1, NESTED) + "inner"), lines(body));
    }

    @Test
    void writesNothingForAnItemThatHoldsNothing(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<itemizedlist><listitem/><listitem><simpara>a</simpara></listitem></itemizedlist>"
        ).body();
        assertEquals(List.of(numbered(0, LIST) + "a"), lines(body));
    }

    @Test
    void setsTheParagraphsStandingDirectlyInTheItemsOfACompactListCompact(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist spacing=\"compact\"><listitem><simpara>a</simpara><note><simpara>b</simpara></note>"
                + "</listitem></orderedlist>"
        ).body();
        assertEquals(List.of(COMPACT + "a", numbered(0, UNMARKED) + "b"), lines(body));
    }

    @Test
    void setsAPlainParagraphInsideAListCompact(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><formalpara><title>T</title><para>p</para></formalpara></listitem>"
                + "</orderedlist>"
        ).body();
        assertEquals(List.of(COMPACT + "T", numbered(0, UNMARKED) + "p"), lines(body));
    }

    @Test
    void opensAPassageAfterAList(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<itemizedlist><listitem><simpara>a</simpara></listitem></itemizedlist><simpara>after</simpara>"
        ).body();
        assertEquals(FIRST + "after", lines(body).getLast());
    }

    @Test
    void keepsATitledListTogetherWithItsTitleUnderItsIdentifier(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<itemizedlist xml:id=\"ul\"><title>Title</title><listitem><simpara>a</simpara></listitem>"
                + "</itemizedlist>"
        ).body();
        assertEquals(
            List.of(
                "<w:bookmarkStart w:id=\"49\" w:name=\"ul\" />", FIRST + "Title", numbered(0, LIST) + "a",
                "<w:bookmarkEnd w:id=\"49\" />"
            ),
            lines(body)
        );
    }

    @Test
    void leavesOutTheIdentifierOfAnUntitledListAndOfItsItems(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<itemizedlist xml:id=\"ul\"><listitem xml:id=\"li\"><simpara>a</simpara></listitem></itemizedlist>"
        ).body();
        assertEquals(List.of(numbered(0, LIST) + "a"), lines(body));
    }

    @Test
    void setsAPlainParagraphOfANoteReferredToFromAListCompactWithoutNumberingIt(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<itemizedlist><listitem><simpara>a<footnote><formalpara><title>T</title><para>p</para></formalpara>"
                + "</footnote></simpara></listitem></itemizedlist>"
        );
        assertTrue(
            written.text("word/footnotes.xml").contains(
                "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /></w:pPr><w:r><w:t xml:space=\"preserve\">T</w:t></w:r></w:p>"
            ),
            written.text("word/footnotes.xml")
        );
    }

    @Test
    void startsTheListsOfANoteAtTheOutermostLevel(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<itemizedlist><listitem><simpara>a<footnote><itemizedlist><listitem><simpara>n</simpara></listitem>"
                + "</itemizedlist></footnote></simpara></listitem></itemizedlist>"
        );
        assertTrue(
            written.text("word/footnotes.xml").contains(
                "<w:pStyle w:val=\"FootnoteText\" />" + numbers(0, NESTED)
            ),
            written.text("word/footnotes.xml")
        );
    }

    @Test
    void stopsAtAnElementAListCannotHold(@TempDir Path root) {
        FailedRunException exception = assertThrows(
            FailedRunException.class,
            () -> WrittenDocx.article(root, "<orderedlist><simpara>a</simpara></orderedlist>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <simpara> inside <orderedlist>", exception.getMessage()
        );
    }

    @Test
    void stopsAtTextAListHolds(@TempDir Path root) {
        FailedRunException exception = assertThrows(
            FailedRunException.class,
            () -> WrittenDocx.article(root, "<itemizedlist>loose</itemizedlist>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook text \"loose\" inside <itemizedlist>", exception.getMessage()
        );
    }

    private static String numbers(int level, int list) {
        return "<w:numPr><w:ilvl w:val=\"%d\" /><w:numId w:val=\"%d\" /></w:numPr>".formatted(level, list);
    }

    private static String numbered(int level, int list) {
        return "<w:p><w:pPr>" + numbers(level, list) + "</w:pPr>";
    }

    /*
     * Each element of a body, a paragraph as its opening and the text of its runs.
     */
    private static List<String> lines(String body) {
        return body.lines().map(String::strip).map(ListTest::opening).toList();
    }

    private static String opening(String line) {
        int end = line.indexOf("</w:pPr>");
        return end < 0 ? line : line.substring(0, end + "</w:pPr>".length()) + line.replaceAll("<[^>]*>", "");
    }
}
