package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The table of contents a converted DOCX ships with entries already written into it.
 *
 * <p>The field and the headings are written the way the converter writes them, so each case reads
 * the result a reader who never updates fields is shown.
 */
class FilledContentsTest {

    private static final String TITLE = "<w:p><w:pPr><w:pStyle w:val=\"TOCHeading\" /></w:pPr>"
        + "<w:r><w:t xml:space=\"preserve\">Spis treści</w:t></w:r></w:p>";

    private static final String UNTITLED = "<w:p><w:pPr><w:pStyle w:val=\"TOCHeading\" />"
        + "<w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"0\" /></w:numPr></w:pPr>"
        + "<w:r><w:t xml:space=\"preserve\">Spis treści</w:t></w:r></w:p>";

    private static final String INSTRUCTION = "<w:instrText xml:space=\"preserve\">TOC \\o &quot;1-5&quot; \\h \\z \\u"
        + "</w:instrText><w:fldChar w:fldCharType=\"separate\" />";

    private static final String OPENING = "<w:fldChar w:fldCharType=\"begin\" />" + INSTRUCTION;

    private static final String FIELD = "<w:p><w:r><w:fldChar w:fldCharType=\"begin\" w:dirty=\"true\" />"
        + INSTRUCTION + "<w:fldChar w:fldCharType=\"end\" /></w:r></w:p>";

    private static final String SETTLED = "<w:p><w:r>" + OPENING + "<w:fldChar w:fldCharType=\"end\" /></w:r></w:p>";

    private static final String NUMBERED = style(1, "9001") + style(2, "9001") + style(3, "9001");

    @Test
    void listsEveryHeadingNumberedAndLinkedToItsAnchor() {
        String body = heading(1, "Wstęp") + heading(2, "Zakres &amp; cel") + heading(3, "Szczegóły")
            + heading(1, "Installation");
        assertEquals(
            UNTITLED
                + "<w:p><w:pPr><w:pStyle w:val=\"TOC1\" /></w:pPr><w:r>" + OPENING + "</w:r>"
                + link("_Toc1", "1.", "Wstęp") + "</w:p>"
                + entry(2, "_Toc2", "1.1.", "Zakres &amp; cel")
                + entry(3, "_Toc3", "1.1.1.", "Szczegóły")
                + "<w:p><w:pPr><w:pStyle w:val=\"TOC1\" /></w:pPr>" + link("_Toc4", "2.", "Installation")
                + "<w:r><w:fldChar w:fldCharType=\"end\" /></w:r></w:p>"
                + anchored(1, "Wstęp", 0, "_Toc1") + anchored(2, "Zakres &amp; cel", 1, "_Toc2")
                + anchored(3, "Szczegóły", 2, "_Toc3") + anchored(1, "Installation", 3, "_Toc4"),
            new FilledContents(NUMBERED).applied(TITLE + FIELD + body)
        );
    }

    @Test
    void startsTheBodyOnThePageAfterTheTable() {
        String opening = "<w:sdt><w:sdtPr><w:docPartObj><w:docPartGallery w:val=\"Table of Contents\" />"
            + "</w:docPartObj></w:sdtPr><w:sdtContent>";
        String other = "<w:sdt><w:sdtContent><w:p><w:r><w:t>Inny blok</w:t></w:r></w:p></w:sdtContent></w:sdt>";
        String filled = new FilledContents(NUMBERED).applied(
            opening + TITLE + FIELD + "</w:sdtContent></w:sdt>" + other + heading(1, "Wstęp")
        );
        assertEquals(
            "</w:sdtContent></w:sdt><w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\" w:line=\"20\""
                + " w:lineRule=\"exact\" /></w:pPr><w:r><w:br w:type=\"page\" /></w:r></w:p>" + other
                + anchored(1, "Wstęp", 0, "_Toc1"),
            filled.substring(filled.indexOf("</w:sdtContent></w:sdt>"))
        );
    }

    @Test
    void restartsTheDeeperNumbersUnderEachNewSection() {
        String filled = new FilledContents(NUMBERED).applied(
            FIELD + heading(1, "Scope") + heading(2, "Terms") + heading(1, "Zakres") + heading(2, "Pojęcia")
        );
        assertTrue(filled.contains(entry(2, "_Toc2", "1.1.", "Terms")));
        assertTrue(filled.contains(entry(1, "_Toc3", "2.", "Zakres")));
        assertTrue(filled.contains(link("_Toc4", "2.1.", "Pojęcia")));
    }

    @Test
    void writesNoNumbersWhereTheHeadingStylesAreBoundToNoHeadingNumbering() {
        String filled = new FilledContents(style(1, "7")).applied(FIELD + heading(1, "Scope") + heading(1, "Zakres"));
        assertEquals(
            "<w:p><w:pPr><w:pStyle w:val=\"TOC1\" /></w:pPr><w:r>" + OPENING + "</w:r>"
                + "<w:hyperlink w:anchor=\"_Toc1\" w:history=\"1\"><w:r><w:t xml:space=\"preserve\">Scope</w:t></w:r>"
                + "</w:hyperlink></w:p>",
            filled.substring(0, filled.indexOf("</w:p>") + "</w:p>".length())
        );
    }

    @Test
    void passesOverHeadingsThatSayNothingOrStandDeeperThanTheTableReaches() {
        String empty = "<w:p><w:pPr><w:pStyle w:val=\"Heading1\" /></w:pPr><w:r><w:t xml:space=\"preserve\"> "
            + "</w:t></w:r></w:p>";
        String sixth = heading(6, "Szósty poziom");
        String filled = new FilledContents(NUMBERED).applied(FIELD + empty + sixth + heading(1, "Only"));
        assertEquals(
            "<w:p><w:pPr><w:pStyle w:val=\"TOC1\" /></w:pPr><w:r>" + OPENING + "</w:r>"
                + link("_Toc1", "1.", "Only") + "<w:r><w:fldChar w:fldCharType=\"end\" /></w:r></w:p>"
                + empty + sixth + anchored(1, "Only", 0, "_Toc1"),
            filled
        );
    }

    @Test
    void numbersTheNewAnchorsAfterEveryAnchorTheDocumentCarries() {
        String existing = "<w:bookmarkStart w:id=\"7\" w:name=\"terms\" /><w:bookmarkEnd w:id=\"7\" />";
        String filled = new FilledContents(NUMBERED).applied(FIELD + existing + heading(1, "Terms"));
        assertEquals(
            existing + anchored(1, "Terms", 8, "_Toc1"),
            filled.substring(filled.indexOf(existing))
        );
    }

    @Test
    void leavesAnEmptyFieldUnmarkedWhereTheDocumentHasNoHeadingToList() {
        String document = TITLE + FIELD + "<w:p><w:r><w:t>Tylko tekst.</w:t></w:r></w:p>";
        assertEquals(
            UNTITLED + SETTLED + "<w:p><w:r><w:t>Tylko tekst.</w:t></w:r></w:p>",
            new FilledContents(NUMBERED).applied(document)
        );
    }

    @Test
    void leavesADocumentWithoutATableOfContentsAsItStands() {
        String document = heading(1, "Scope") + "<w:p><w:r><w:t>Text.</w:t></w:r></w:p>";
        assertEquals(document, new FilledContents(NUMBERED).applied(document));
    }

    @Test
    void writesTheSameTableWhenAppliedToItsOwnResult() {
        String once = new FilledContents(NUMBERED).applied(TITLE + FIELD + heading(1, "Zakres"));
        assertEquals(once, new FilledContents(NUMBERED).applied(once));
    }

    private static String style(int level, String numbering) {
        return "<w:style w:type=\"paragraph\" w:styleId=\"Heading%d\"><w:pPr><w:numPr>".formatted(level)
            + "<w:ilvl w:val=\"" + (level - 1) + "\" /><w:numId w:val=\"" + numbering + "\" /></w:numPr>"
            + "</w:pPr></w:style>";
    }

    private static String heading(int level, String title) {
        return headed(level) + "<w:r><w:t xml:space=\"preserve\">" + title + "</w:t></w:r></w:p>";
    }

    private static String anchored(int level, String title, int identifier, String name) {
        return headed(level)
            + "<w:bookmarkStart w:id=\"" + identifier + "\" w:name=\"" + name + "\" />"
            + "<w:r><w:t xml:space=\"preserve\">" + title + "</w:t></w:r>"
            + "<w:bookmarkEnd w:id=\"" + identifier + "\" /></w:p>";
    }

    private static String entry(int level, String anchor, String number, String title) {
        return "<w:p><w:pPr><w:pStyle w:val=\"TOC%d\" /></w:pPr>".formatted(level) + link(anchor, number, title)
            + "</w:p>";
    }

    private static String headed(int level) {
        return "<w:p><w:pPr><w:pStyle w:val=\"Heading%d\" /></w:pPr>".formatted(level);
    }

    private static String link(String anchor, String number, String title) {
        return "<w:hyperlink w:anchor=\"" + anchor + "\" w:history=\"1\">"
            + "<w:r><w:t xml:space=\"preserve\">" + number + "</w:t></w:r><w:r><w:tab /></w:r>"
            + "<w:r><w:t xml:space=\"preserve\">" + title + "</w:t></w:r></w:hyperlink>";
    }
}
