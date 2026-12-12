package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import org.junit.jupiter.api.Test;

/**
 * Nested link formatting reaches the DOCX writer as code inside a link, including mixed content.
 */
class DocbookCodeLinksTest {

    private static final String OPENING = "<article xmlns=\"http://docbook.org/ns/docbook\">";

    private static final String CLOSING = "</article>";

    private static final String LINK = "<link linkend=\"sample\">";

    private static final String NO_BREAK_SPACE = Character.toString(160);

    @Test
    void keepsPlainLiteralsAndOrdinaryLinksByteForByte() {
        String document = OPENING + "<simpara><literal>plain</literal> " + LINK + "ordinary</link></simpara>" + CLOSING;
        assertEquals(document, new DocbookCodeLinks(document).normalized());
    }

    @Test
    void preservesLinksAndEmphasisInsideAPartlyLinkedLiteral() {
        String document = OPENING + "<simpara><literal>prefix <emphasis role=\"strong\">"
            + LINK + "sample</link></emphasis> suffix &amp; end</literal></simpara>" + CLOSING;
        String written = new DocbookCodeLinks(document).normalized();
        assertTrue(written.contains(LINK + "<literal>sample</literal></link>"), written);
        assertTrue(written.contains("<literal>prefix</literal> <emphasis role=\"strong\">"), written);
        assertTrue(written.contains(" <literal>suffix &amp; end</literal>"), written);
        assertFalse(written.contains("<literal><link"), written);
    }

    @Test
    void preservesEmphasisInsideALinkWhoseLabelIsCode() {
        String document = OPENING + "<simpara>" + LINK
            + "<literal><emphasis role=\"strong\">sample</emphasis></literal></link></simpara>" + CLOSING;
        String written = new DocbookCodeLinks(document).normalized();
        assertTrue(written.contains("<emphasis role=\"strong\"><literal>sample</literal></emphasis>"), written);
        assertTrue(written.contains(LINK), written);
    }

    @Test
    void reportsMalformedMarkupInsteadOfLosingTheLink() {
        assertThrows(
            FailedRunException.class,
            () -> new DocbookCodeLinks(OPENING + "<literal><link>sample</literal>" + CLOSING).normalized()
        );
    }

    @Test
    void preservesNamedEntitiesOutsideTheLinkAndLiteralEntityTextInsideIt() {
        String prefix = OPENING + "<simpara>&nbsp; &copy; ";
        String document = prefix + "<literal>" + LINK + "sample&nbsp;&amp;nbsp;</link></literal></simpara>" + CLOSING;
        String written = new DocbookCodeLinks(document).normalized();
        assertTrue(written.startsWith(prefix), written);
        assertTrue(written.contains("sample" + NO_BREAK_SPACE + "&amp;nbsp;"), written);
        assertFalse(written.contains("<literal><link"), written);
    }
}
