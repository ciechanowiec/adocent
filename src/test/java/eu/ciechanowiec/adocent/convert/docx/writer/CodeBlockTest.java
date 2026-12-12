package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.content.CodeBlock;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Blocks of code are paragraphs in the source code style, a run for each line or each piece of a
 * token, with a line break between two lines.
 */
class CodeBlockTest {

    private static final String SOURCE = "<w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /></w:pPr>";

    private static final String BREAK = "<w:r><w:br /></w:r>";

    private static final String OPENING = "    " + SOURCE;

    private static final String END = "</w:p>\n";

    @Test
    void writesALineOfPlainCodeAsOneVerbatimRunAndALineEndAsABreak(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<programlisting>one  two\n  three</programlisting>").body();
        assertEquals(OPENING + verbatim("one  two") + BREAK + verbatim("  three") + END, body);
    }

    @Test
    void dropsTheLineEndsThatOpenAndCloseTheCodeAndWritesNoRunForAnEmptyLine(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<screen>\n\na\n\n\nb\n\n</screen>").body();
        assertEquals(OPENING + verbatim("a") + BREAK + BREAK + BREAK + verbatim("b") + END, body);
    }

    @Test
    void writesCodeThatHoldsNothingAsAParagraphWithoutRuns(@TempDir Path root) {
        assertEquals(OPENING + END, WrittenDocx.article(root, "<programlisting/>").body());
    }

    @Test
    void readsTheMarkupInsideCodeAsItsText(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<programlisting language=\"text\">see <link xl:href=\"https://example.com\">the site</link>,"
                + " <emphasis>this</emphasis> and <literal>that</literal> (1)</programlisting>"
        ).body();
        assertEquals(OPENING + verbatim("see the site, this and that (1)") + END, body);
    }

    @Test
    void setsOutATabAsTheSpacesUpToTheNextStopOfItsLineOfTheSource(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<screen>ab\tc\n\td</screen>").body();
        assertEquals(OPENING + verbatim("ab  c") + BREAK + verbatim("    d") + END, body);
    }

    @Test
    void writesEachTokenOfHighlightedCodeInTheStyleOfItsType(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<programlisting language=\"java\">int a = 1; // one\nreturn \"x\";</programlisting>"
        ).body();
        assertEquals(
            OPENING + token("DataTypeTok", "int") + token("NormalTok", " a ") + token("OperatorTok", "=")
                + token("NormalTok", " ") + token("DecValTok", "1") + token("OperatorTok", ";") + token(
                    "NormalTok", " "
                )
                + token("CommentTok", "// one") + BREAK + token("KeywordTok", "return") + token("NormalTok", " ")
                + token("StringTok", "\"x\"") + token("OperatorTok", ";") + END,
            body
        );
    }

    @Test
    void writesCodeInALanguageRougeKnowsAsPlainTextUnhighlighted(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<programlisting language=\"text\">int a;</programlisting>"
                + "<programlisting language=\"nosuchlanguage\">int b;</programlisting>"
        ).body();
        assertEquals(
            OPENING + verbatim("int a;") + END + OPENING + verbatim("int b;") + END, body
        );
    }

    @Test
    void opensAPassageWithTheParagraphAfterCode(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><programlisting>x</programlisting><simpara>b</simpara>"
        ).body();
        String first = "<w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";
        assertTrue(body.endsWith(first + "<w:r><w:t xml:space=\"preserve\">b</w:t></w:r>" + END), body);
    }

    @Test
    void keepsCodeUnderItsIdentifier(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<programlisting xml:id=\"listing\">x</programlisting>").body();
        assertEquals(
            "    <w:bookmarkStart w:id=\"49\" w:name=\"listing\" />\n    " + SOURCE + verbatim("x")
                + "</w:p>\n    <w:bookmarkEnd w:id=\"49\" />\n",
            body
        );
    }

    @Test
    void readsAMonospacedLiteralLayoutStandingInAParagraphAsCode(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<para><literallayout class=\"monospaced\">+--+\n|  |</literallayout></para>"
        ).body();
        assertEquals(OPENING + verbatim("+--+") + BREAK + verbatim("|  |") + END, body);
    }

    @Test
    void setsCodeInsideAQuotationInTheSourceCodeStyle(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<abstract><simpara>q</simpara><screen>x</screen></abstract>").body();
        assertTrue(body.contains(SOURCE + verbatim("x") + "</w:p>"), body);
    }

    @Test
    void returnsTheCodeAsItsText() {
        assertEquals("a\n\nb", new CodeBlock("\n\na\n\nb\n", Optional.empty()).text());
    }

    private static String verbatim(String text) {
        return token("VerbatimChar", text);
    }

    private static String token(String style, String text) {
        return "<w:r><w:rPr><w:rStyle w:val=\"%s\" /></w:rPr><w:t xml:space=\"preserve\">%s</w:t></w:r>"
            .formatted(style, XmlText.escaped(text));
    }
}
