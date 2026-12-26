package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Writing;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphLook;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.PictureFiles;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.TextWidth;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paragraphs are set in the style of the block they stand in, or in a body text style by where they
 * stand.
 */
class ParagraphTest {

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    @Test
    void setsTheFirstParagraphOfADocumentAndAfterAHeadingApartFromTheRest(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><simpara>b</simpara><section><title>S</title><simpara>c</simpara>"
                + "<simpara>d</simpara></section>"
        ).body();
        assertEquals(
            List.of(
                FIRST + "a", BODY + "b", "<w:p><w:pPr><w:pStyle w:val=\"Heading1\" /></w:pPr>S", FIRST + "c", BODY + "d"
            ),
            paragraphs(body)
        );
    }

    @Test
    void writesAMarkerParagraphAsAParagraphHoldingItsBookmarkAlone(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>Before.</simpara><simpara><anchor xml:id=\"adocentbreakrule0\"/></simpara>"
        ).body();
        assertTrue(
            body.endsWith(
                "    " + BODY + "<w:bookmarkStart w:id=\"49\" w:name=\"adocentbreakrule0\" />"
                    + "<w:bookmarkEnd w:id=\"49\" /></w:p>\n"
            ),
            body
        );
    }

    @Test
    void dropsAParagraphThatHoldsNothingOnceTrimmed(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara> \n<footnoteref linkend=\"x\"/> </simpara><simpara>a</simpara>"
        ).body();
        assertEquals(List.of(FIRST + "a"), paragraphs(body));
    }

    @Test
    void splitsAParagraphAroundTheBlocksItHolds(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<para>one <formalpara><title>T</title><para>two</para></formalpara> three</para>"
        ).body();
        assertEquals(List.of(FIRST + "one", BODY + "T", BODY + "two", BODY + "three"), paragraphs(body));
    }

    @Test
    void writesAFormalParagraphAsItsPlainTitleAndBodyInsideItsBookmark(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<formalpara xml:id=\"fp\"><title><anchor xml:id=\"adocentlabel1\"/><emphasis>JSON</emphasis></title>"
                + "<para>Body.</para></formalpara>"
        ).body();
        assertEquals(
            "    <w:bookmarkStart w:id=\"50\" w:name=\"fp\" />\n    " + FIRST
                + "<w:bookmarkStart w:id=\"49\" w:name=\"adocentlabel1\" /><w:bookmarkEnd w:id=\"49\" /><w:r><w:rPr>"
                + "<w:i /><w:iCs /></w:rPr><w:t xml:space=\"preserve\">JSON</w:t></w:r></w:p>\n    " + BODY
                + "<w:r><w:t xml:space=\"preserve\">Body.</w:t></w:r></w:p>\n    <w:bookmarkEnd w:id=\"50\" />\n",
            body
        );
    }

    @Test
    void writesNoTitleOfAFormalParagraphWhoseTitleHoldsNothing(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<formalpara><title> </title><para>Body.</para></formalpara>").body();
        assertEquals(List.of(FIRST + "Body."), paragraphs(body));
    }

    @Test
    void writesAFreeStandingHeadingAsStrongBodyText(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><bridgehead xml:id=\"d\" renderas=\"sect2\"> Discrete </bridgehead>"
        ).body();
        assertTrue(
            body.endsWith(
                BODY + "<w:r><w:rPr><w:b /><w:bCs /></w:rPr><w:t xml:space=\"preserve\">Discrete</w:t></w:r></w:p>\n"
            ),
            body
        );
    }

    @Test
    void setsAPlainParagraphCompactInsideAListOrATable(@TempDir Path root) {
        WrittenMarkup output = new WrittenMarkup();
        Writing writing = new Writing(0, new PictureFiles(new ProjectRepository(root), root), TextWidth.UNSET);
        Body body = new Body(writing, output, new ParagraphLook(Optional.empty(), true));
        new Paragraph(Inlines.of(new Characters("plain")), true).written(body);
        new Paragraph(Inlines.of(new Characters("para")), false).written(body);
        assertEquals(
            List.of(
                "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /></w:pPr><w:r><w:t xml:space=\"preserve\">plain</w:t>"
                    + "</w:r></w:p>",
                BODY + "<w:r><w:t xml:space=\"preserve\">para</w:t></w:r></w:p>"
            ),
            output.pieces()
        );
    }

    /*
     * Each paragraph of a body, as its opening and the text of its runs.
     */
    private static List<String> paragraphs(String body) {
        return body.lines().map(String::strip).map(ParagraphTest::opening).toList();
    }

    private static String opening(String line) {
        return line.substring(0, line.indexOf("</w:pPr>") + "</w:pPr>".length()) + line.replaceAll("<[^>]*>", "");
    }
}
