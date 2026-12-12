package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Quotations are written as block text closed by their attribution, verses line by line as they
 * stand, and monospaced layouts as source code.
 */
class QuotationTest {

    private static final String DASH = String.valueOf((char) 0x2014);

    private static final String NO_BREAK = String.valueOf((char) 0xA0);

    private static final String QUOTED = "<w:p><w:pPr><w:pStyle w:val=\"BlockText\" /></w:pPr>";

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    private static final String END = "</w:p>\n";

    private static final String NEXT = "</w:p>\n    ";

    private static final int STOP = 4;

    private static final String RUN = "<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r>";

    private static final String BREAK = "<w:r><w:br /></w:r>";

    private static final String CODE
        = "<w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" /></w:rPr><w:t xml:space=\"preserve\">%s</w:t></w:r>";

    @Test
    void closesAQuotationWithItsAttributionAsItStandsAfterAnEmDash(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, """
                <blockquote><attribution>
                Someone
                <citetitle>Some Book</citetitle>
                </attribution><simpara>Quoted.</simpara></blockquote>\
                """
        ).body();
        assertEquals(
            "    " + QUOTED + RUN.formatted("Quoted.") + NEXT + QUOTED + RUN.formatted(DASH + " ") + RUN
                .formatted(" ")
                + RUN.formatted("Someone") + RUN.formatted(" ") + RUN.formatted("Some Book") + RUN.formatted(" ")
                + END,
            body
        );
    }

    @Test
    void joinsTheEmDashWithAnAttributionThatOpensWithText(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<epigraph><attribution>Epi Author</attribution><simpara>epi</simpara></epigraph>"
        ).body();
        assertTrue(body.endsWith(QUOTED + RUN.formatted(DASH + " Epi Author") + END), body);
    }

    @Test
    void writesAQuotationWithoutAttributionAsItsBlockTextAlone(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<blockquote xml:id=\"q\"><simpara>Quoted.</simpara></blockquote>")
            .body();
        assertEquals("    " + QUOTED + RUN.formatted("Quoted.") + END, body);
    }

    @Test
    void keepsATitledQuotationTogetherWithItsTitleUnderItsIdentifier(@TempDir Path root) {
        String body = WrittenDocx.article(
            root,
            "<simpara>a</simpara><blockquote xml:id=\"q\"><title>Title</title><simpara>Quoted.</simpara></blockquote>"
        ).body();
        assertTrue(
            body.endsWith(
                "    <w:bookmarkStart w:id=\"49\" w:name=\"q\" />\n    " + BODY + RUN.formatted("Title")
                    + NEXT
                    + QUOTED + RUN.formatted("Quoted.") + "</w:p>\n    <w:bookmarkEnd w:id=\"49\" />\n"
            ),
            body
        );
    }

    @Test
    void opensAPassageAfterAQuotation(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><blockquote><simpara>q</simpara></blockquote><simpara>after</simpara>"
        ).body();
        assertTrue(body.endsWith(FIRST + RUN.formatted("after") + END), body);
    }

    @Test
    void writesAVerseLineByLineWithItsSpacesUnbroken(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, """
                <blockquote><literallayout>Verse <emphasis>bold</emphasis> text
                  indented

                last
                </literallayout></blockquote>\
                """
        ).body();
        assertEquals(
            "    " + QUOTED + RUN.formatted("Verse" + NO_BREAK)
                + "<w:r><w:rPr><w:i /><w:iCs /></w:rPr><w:t xml:space=\"preserve\">bold</w:t></w:r>"
                + RUN.formatted(NO_BREAK + "text") + BREAK + RUN.formatted(NO_BREAK + NO_BREAK + "indented") + BREAK
                + BREAK
                + RUN.formatted("last") + BREAK + END,
            body
        );
    }

    @Test
    void expandsATabOfAVerseToItsNextStopInTheSource(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<literallayout>a\tb\nabcd\te</literallayout>").body();
        assertEquals(
            "    " + FIRST + RUN.formatted("a" + NO_BREAK.repeat(STOP) + "b") + BREAK + RUN.formatted(
                "abcd" + NO_BREAK.repeat(STOP) + "e"
            )
                + END,
            body
        );
    }

    @Test
    void writesNoParagraphForAVerseThatHoldsNothing(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<literallayout></literallayout><simpara>a</simpara>").body();
        assertEquals("    " + FIRST + RUN.formatted("a") + END, body);
    }

    @Test
    void writesAMonospacedLayoutAsSourceCodeWithoutTheLineEndsAtItsEnds(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, """
                <literallayout xml:id="l" class="monospaced">

                  first <emphasis>x</emphasis>

                last
                </literallayout><simpara>after</simpara>\
                """
        ).body();
        assertEquals(
            "    <w:bookmarkStart w:id=\"49\" w:name=\"l\" />\n    "
                + "<w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /></w:pPr>"
                + CODE.formatted("  first x") + BREAK + BREAK + CODE.formatted("last") + END
                + "    <w:bookmarkEnd w:id=\"49\" />\n    " + FIRST + RUN.formatted("after") + END,
            body
        );
    }

    @Test
    void writesAMonospacedLayoutThatHoldsNothingAsAnEmptySourceCodeParagraph(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<literallayout class=\"monospaced\">\n</literallayout>").body();
        assertEquals("    <w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /></w:pPr></w:p>\n", body);
    }

    @Test
    void readsTheTitleOfACitedWorkInRunningTextAsTheTextItHolds(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<simpara>See <citetitle>Some Book</citetitle>.</simpara>").body();
        assertEquals("    " + FIRST + RUN.formatted("See Some Book.") + END, body);
    }
}
