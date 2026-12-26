package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Sections are written as headings inside the bookmarks of their identifiers.
 */
class SectionsTest {

    private static final String BOOK = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
        + "<book xmlns=\"http://docbook.org/ns/docbook\" version=\"5.0\" xml:lang=\"en\">";

    @Test
    void numbersTheBookmarkOfASectionAfterTheSectionsInsideIt(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<section xml:id=\"a\"><title>A</title><section xml:id=\"b\"><title>B</title>"
                + "<simpara>b</simpara></section></section><section xml:id=\"c\"><title>C</title></section>"
        ).body();
        assertEquals(
            List.of(
                "<w:bookmarkStart w:id=\"50\" w:name=\"a\" />", heading(1, "A"),
                "<w:bookmarkStart w:id=\"49\" w:name=\"b\" />", heading(2, "B"),
                "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>" + text("b") + "</w:p>",
                "<w:bookmarkEnd w:id=\"49\" />", "<w:bookmarkEnd w:id=\"50\" />",
                "<w:bookmarkStart w:id=\"51\" w:name=\"c\" />", heading(1, "C"), "<w:bookmarkEnd w:id=\"51\" />"
            ),
            body.lines().map(String::strip).toList()
        );
    }

    @Test
    void namesTheBookmarkOfAGeneratedIdentifierByItsDigest(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<section xml:id=\"_alpha\"><title>Alpha</title></section>").body();
        assertTrue(
            body.contains("<w:bookmarkStart w:id=\"49\" w:name=\"Xba8af6b854c2c9740036cad347f063b96c197ee\" />")
        );
    }

    @Test
    void writesASectionWithoutAnIdentifierWithoutABookmark(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simplesect><title>Plain <emphasis>title</emphasis></title></simplesect>"
        ).body();
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"Heading1\" /></w:pPr><w:r><w:t xml:space=\"preserve\">Plain</w:t></w:r>"
                + "<w:r><w:t xml:space=\"preserve\"> </w:t></w:r><w:r><w:rPr><w:i /><w:iCs /></w:rPr>"
                + "<w:t xml:space=\"preserve\">title</w:t></w:r></w:p>\n",
            body
        );
    }

    @Test
    void movesEveryHeadingOneLevelInWhenTheBookHasParts(@TempDir Path root) {
        String body = WrittenDocx.of(
            root, BOOK + "<preface><title>P</title></preface><part><title>Part</title><partintro><simpara>i</simpara>"
                + "</partintro><chapter><title>C</title><section><title>S</title></section></chapter></part></book>",
            "en-US"
        ).body();
        assertEquals(
            "Heading2 P Heading1 Part FirstParagraph i Heading2 C Heading3 S",
            outline(body)
        );
    }

    @Test
    void writesTheTextOfAColophonIntoTheSectionBeforeItWithoutItsTitle(@TempDir Path root) {
        String body = WrittenDocx.of(
            root, BOOK + "<chapter xml:id=\"c\"><title>C</title></chapter><colophon><title>Gone</title>"
                + "<simpara>Kept</simpara></colophon><index><title>Index</title></index></book>",
            "en-US"
        ).body();
        assertTrue(body.endsWith("Kept</w:t></w:r></w:p>\n    <w:bookmarkEnd w:id=\"49\" />\n"), body);
        assertFalse(body.contains("Gone") || body.contains("Index"), body);
    }

    @Test
    void writesAnEmptyTitleAsAnEmptyHeading(@TempDir Path root) {
        String body = WrittenDocx.of(root, BOOK + "<preface><title></title></preface><chapter/></book>", "en-US")
            .body();
        String empty = "<w:p><w:pPr><w:pStyle w:val=\"Heading1\" /></w:pPr></w:p>";
        assertEquals(List.of(empty, empty), body.lines().map(String::strip).toList());
    }

    private static String heading(int level, String text) {
        return "<w:p><w:pPr><w:pStyle w:val=\"Heading%s\" /></w:pPr>".formatted(level) + text(text) + "</w:p>";
    }

    private static String text(String text) {
        return "<w:r><w:t xml:space=\"preserve\">" + text + "</w:t></w:r>";
    }

    /*
     * The styles and texts of the paragraphs of a body, separated by single spaces.
     */
    private static String outline(String body) {
        String named = body.replaceAll(
            "<w:pStyle w:val=\"(\\w+)\" />|<w:t xml:space=\"preserve\">([^<]*)</w:t>|<[^>]*>|\\s", "$1$2 "
        );
        return named.replaceAll("\\s+", " ").strip();
    }
}
