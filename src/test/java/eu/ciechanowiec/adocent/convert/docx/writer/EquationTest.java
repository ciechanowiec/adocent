package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Equations are written as their source, set as code.
 */
class EquationTest {

    private static final String SOURCE = "<w:p><w:pPr><w:pStyle w:val=\"SourceCode\" /></w:pPr>";

    private static final String VERBATIM = "<w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" /></w:rPr>";

    @Test
    void writesAnEquationStandingOnItsOwnAsABlockOfItsSource(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, """
                <informalequation>
                <alt><![CDATA[a < b]]></alt>
                <mathphrase><![CDATA[\\sum_{i=1}^n i
                x < y]]></mathphrase>
                </informalequation>\
                """
        ).body();
        assertEquals(
            "    " + SOURCE + VERBATIM + "<w:t xml:space=\"preserve\">\\sum_{i=1}^n i</w:t></w:r><w:r><w:br /></w:r>"
                + VERBATIM + "<w:t xml:space=\"preserve\">x &lt; y</w:t></w:r></w:p>\n",
            body
        );
    }

    @Test
    void writesAFormalEquationWithoutItsTitleUnderItsIdentifier(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<equation xml:id=\"e\"><title>Titled</title><alt>a</alt><mathphrase>a</mathphrase></equation>"
        ).body();
        assertEquals(
            "    <w:bookmarkStart w:id=\"49\" w:name=\"e\" />\n    " + SOURCE + VERBATIM
                + "<w:t xml:space=\"preserve\">a</w:t></w:r></w:p>\n    <w:bookmarkEnd w:id=\"49\" />\n",
            body
        );
    }

    @Test
    void writesAnEquationInRunningTextAsAPieceOfCodeOfItsSource(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>So <inlineequation><alt>x</alt><mathphrase><![CDATA[ x^2  +\ny ]]></mathphrase>"
                + "</inlineequation>.</simpara>"
        ).body();
        assertTrue(body.contains(VERBATIM + "<w:t xml:space=\"preserve\">x^2 + y</w:t></w:r>"), body);
    }

    @Test
    void refusesAnEquationThatHoldsNoSource(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class,
            () -> WrittenDocx.article(
                root, "<informalequation><mml:math xmlns:mml=\"http://www.w3.org/1998/Math/MathML\"><mml:mn>4"
                    + "</mml:mn></mml:math></informalequation>"
            )
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook <informalequation> that holds no <mathphrase>, such as one"
                + " written in AsciiMath, which the renderer writes as MathML",
            refusal.getMessage()
        );
    }
}
