package eu.ciechanowiec.adocent.convert.docx.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Table links gain enough leading without reducing spacing an author already supplied.
 */
class CodeLinkSpacingTest {

    private static final String OPENING = "<w:p><w:pPr>";

    private static final String CLOSING = "</w:pPr><w:r><w:t>sample</w:t></w:r></w:p>";

    @ParameterizedTest
    @ValueSource(strings = {"", "w:before=\"60\"", "w:line=\"240\"", "w:line=\"264\" w:lineRule=\"auto\""})
    void expandsTightOrUnspecifiedAutomaticLeading(String attributes) {
        String paragraph = OPENING + "<w:spacing " + attributes + " />" + CLOSING;
        String written = new CodeLinkSpacing().applied(paragraph);
        assertTrue(written.contains("w:line=\"300\""), written);
        assertTrue(written.contains("w:lineRule=\"auto\""), written);
        assertEquals(written, new CodeLinkSpacing().applied(written));
    }

    @ParameterizedTest
    @ValueSource(strings = {"300", "384", "480"})
    void preservesLargerAutomaticLeading(String line) {
        String paragraph = OPENING + "<w:spacing w:line=\"" + line + "\" w:lineRule=\"auto\" />" + CLOSING;
        assertEquals(paragraph, new CodeLinkSpacing().applied(paragraph));
    }

    @ParameterizedTest
    @ValueSource(strings = {"exact", "atLeast"})
    void preservesAnExplicitPhysicalLineHeight(String rule) {
        String paragraph = OPENING + "<w:spacing w:line=\"240\" w:lineRule=\"" + rule + "\" />" + CLOSING;
        assertEquals(paragraph, new CodeLinkSpacing().applied(paragraph));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<w:p>", "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /></w:pPr>"})
    void addsLeadingWhenTheParagraphHasNoSpacingElement(String opening) {
        String written = new CodeLinkSpacing().applied(opening + "<w:r><w:t>sample</w:t></w:r></w:p>");
        assertTrue(written.contains("w:line=\"300\""), written);
        assertTrue(written.contains("w:lineRule=\"auto\""), written);
    }
}
