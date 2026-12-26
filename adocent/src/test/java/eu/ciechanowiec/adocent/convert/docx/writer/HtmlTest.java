package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An HTML paragraph that a passthrough carries into the DocBook is written as the paragraphs its
 * stretches of text make.
 */
class HtmlTest {

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    private static final String END = "</w:p>\n";

    private static final String NEXT = "</w:p>\n    ";

    private static final String RUN = "<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r>";

    @Test
    void writesEveryStretchOfTextOfAnHtmlParagraphAsAParagraphOfItsOwn(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<p>Raw <emphasis>p</emphasis> text\nover lines</p><p/>").body();
        assertEquals(
            "    " + FIRST + RUN.formatted("Raw") + NEXT + BODY + RUN.formatted("p") + NEXT + BODY
                + RUN.formatted("text") + RUN.formatted(" ") + RUN.formatted("over lines") + END,
            body
        );
    }

    @Test
    void readsABlockInsideAnHtmlParagraphAsABlock(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<p>a<simpara>b</simpara></p>").body();
        assertEquals(
            "    " + FIRST + RUN.formatted("a") + NEXT + BODY + RUN.formatted("b") + END, body
        );
    }

    @Test
    void setsTheParagraphsOfAnHtmlParagraphInAListCompact(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<itemizedlist><listitem><p>raw</p></listitem></itemizedlist>").body();
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"Compact\" /><w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"1001\" />"
                + "</w:numPr></w:pPr>" + RUN.formatted("raw") + END,
            body
        );
    }

    @Test
    void stopsAtAnElementInsideAnHtmlParagraphTheWriterDoesNotKnow(@TempDir Path root) {
        FailedRunException exception = assertThrows(
            FailedRunException.class, () -> WrittenDocx.article(root, "<p><unknown>x</unknown></p>")
        );
        assertEquals("The DOCX writer cannot convert the DocBook element <unknown> inside <p>", exception.getMessage());
    }
}
