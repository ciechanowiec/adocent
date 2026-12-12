package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The abstract the document properties carry is the plain text of the blocks of the abstract.
 */
class PlainTextTest {

    private static final char DASH = 0x2014;

    @Test
    void carriesTheTextOfListsDefinitionsAndQuotationsWithoutTheLineEndsOfVersesOrCode(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<abstract><simpara>One.</simpara><literallayout class=\"monospaced\">code</literallayout>"
                + "<itemizedlist><listitem><simpara>a</simpara><simpara>b</simpara></listitem></itemizedlist>"
                + "<variablelist><varlistentry><term>T</term><term>U</term><listitem><simpara>d</simpara></listitem>"
                + "</varlistentry></variablelist><blockquote><attribution>Who</attribution><simpara>q</simpara>"
                + "</blockquote><literallayout>v1\nv2</literallayout></abstract>"
        );
        String custom = written.text("docProps/custom.xml");
        assertTrue(custom.contains("name=\"abstract\"><vt:lpwstr>One.abT; Udq" + DASH + " Whov1v2<"), custom);
    }
}
