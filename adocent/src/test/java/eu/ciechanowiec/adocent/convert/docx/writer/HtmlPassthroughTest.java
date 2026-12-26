package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * HTML a passthrough leaves in DocBook is read as the text it holds.
 */
class HtmlPassthroughTest {

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    @Test
    void readsEachPieceOfTextAPassedBlockHoldsAsAParagraphOfItsOwn(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<div class=\"raw\">raw <b>html</b> <br/><img src=\"x.png\"/>\n  </div><p>The \"`lease`\".</p>"
        ).body();
        assertEquals(
            List.of(
                FIRST + text("raw") + "</w:p>", BODY + text("html") + "</w:p>", BODY + text("The \"`lease`\".")
                    + "</w:p>"
            ),
            body.lines().map(String::strip).toList()
        );
    }

    @Test
    void readsPassedHtmlInRunningTextAsTheTextItHolds(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>Passed <u>under</u> and <span class=\"x\">span</span><br/> text.</simpara>"
        ).body();
        assertEquals(FIRST + text("Passed under and span text.") + "</w:p>", body.strip());
    }

    private static String text(String text) {
        return "<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r>".formatted(XmlText.escaped(text));
    }
}
