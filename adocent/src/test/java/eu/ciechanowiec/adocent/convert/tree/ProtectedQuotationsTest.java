package eu.ciechanowiec.adocent.convert.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import org.asciidoctor.Options;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Literal-span boundaries agree with the pinned renderer for both ASCII and Polish surroundings.
 */
class ProtectedQuotationsTest {

    private static final String LONG = "retained ".repeat(12_000).strip();

    @ParameterizedTest
    @ValueSource(
        strings = {
            "x+art. 21^2^+x", "ż+art. 21^2^+ż", "x+art. 21^2^+", "ż+art. 21^2^+",
            "+art. 21^2^+x", "+art. 21^2^+ż", "name:+art. 21^2^+", "nazwa;+art. 21^2^+"
        }
    )
    void preservesVisiblePlusSignsWhenTheNativeInputIsNotAProtectedSpan(String text) {
        String nativeHtml = rendered(text);
        String preparedHtml = rendered(new ProtectedQuotations(text).prepared());
        assertEquals(nativeHtml, preparedHtml);
        assertTrue(nativeHtml.contains("+"), nativeHtml);
    }

    @ParameterizedTest
    @ValueSource(strings = {"(+art. 21^2^+)", "ż++art. 21^2^++ż", "(+art. 21^2^ + x^2^+)", "+art. 21^2^++"})
    void exposesOnlyLegalSuperscriptsInsideActualNativeProtection(String text) {
        String nativeHtml = rendered(text);
        String preparedHtml = rendered(new ProtectedQuotations(text).prepared());
        assertTrue(nativeHtml.contains("21^2^"), nativeHtml);
        assertTrue(preparedHtml.contains("21<sup>2</sup>"), preparedHtml);
        assertFalse(preparedHtml.contains("x<sup>2</sup>"), preparedHtml);
    }

    @Test
    void leavesAnEmptyQuotationEmpty() {
        assertEquals("", new LiteralQuotation("").prepared());
    }

    @Test
    void preservesEscapedMacroBracketsAndLiteralPlusSigns() {
        String text = "pass:s[art. 21^2^ [bracket\\] + <tag>]";
        String html = rendered(new ProtectedQuotations(text).prepared());
        assertTrue(html.contains("21<sup>2</sup> &#91;bracket&#93; + &lt;tag&gt;"), html);
    }

    @ParameterizedTest
    @ValueSource(strings = {"+x^2^ literal+", "++art. 212++", "pass:s[art. 300(15)]"})
    void retainsProtectedPayloadsThatContainNoLegalSuperscript(String text) {
        String prepared = new ProtectedQuotations(text).prepared();
        assertEquals(text, prepared);
        assertEquals(rendered(text), rendered(prepared));
    }

    @Test
    void exposesASuperscriptInAMacroPayloadOfAnyLength() {
        String text = "pass:s[filler [bracket\\] art. 21^2^]";
        String prepared = new ProtectedQuotations(text).prepared();
        assertNotEquals(text, prepared);
        assertEquals(
            prepared.replace("filler", LONG), new ProtectedQuotations(text.replace("filler", LONG)).prepared()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"pass:[<text> +art. 21^2^+ [bracket\\] end]", "pass:q,a[<text> +art. 21^2^+]"})
    void consumesARawPassageOfAnyLengthWhole(String passage) {
        String raw = passage.replace("<text>", LONG);
        String quotation = "(+art. 21^2^+)";
        assertEquals(
            raw + " " + new ProtectedQuotations(quotation).prepared(),
            new ProtectedQuotations(raw + " " + quotation).prepared()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"pass:s[", "pass:["})
    void readsTheTextAfterAnUnclosedPassageOfAnyLength(String opening) {
        String unclosed = opening + LONG + " [bracket\\] ";
        String quotation = "(+art. 21^2^+)";
        assertEquals(
            unclosed + new ProtectedQuotations(quotation).prepared(),
            new ProtectedQuotations(unclosed + quotation).prepared()
        );
    }

    private static String rendered(String text) {
        return new AsciidoctorEngine().converted("[quote]\n" + text, Options.builder().standalone(false).build());
    }
}
