package eu.ciechanowiec.adocent.convert.docx.numbering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleFonts;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Paragraph counters gain matching fonts without altering their numbering or special glyph schemes.
 */
class NumberingFontAliasesTest {

    private static final String FACE = "<w:rFonts w:ascii=\"Example Serif_EmbeddedFont\" />";

    private static NumberingFontAliases correction() {
        String styles = "<w:style w:styleId=\"BodyText\"><w:rPr>"
            + "<w:rFonts w:ascii=\"Example Serif\" /></w:rPr></w:style>";
        DocxArchive archive = new DocxArchive(Map.of()).with(
            "word/fontTable.xml", "<w:font w:name=\"Example Serif_EmbeddedFont\">"
                + "<w:embedRegular r:id=\"face\" /></w:font>"
        );
        return new NumberingFontAliases(new StyleFonts(styles), new FontAliases(archive));
    }

    private static String level(String format, String properties) {
        return "<w:lvl w:ilvl=\"0\"><w:start w:val=\"7\" /><w:numFmt w:val=\"" + format
            + "\" /><w:lvlText w:val=\"%1.\" /><w:pPr><w:ind w:left=\"540\" /></w:pPr>"
            + properties + "</w:lvl>";
    }

    @Test
    void addsTheInheritedBodyFontWhilePreservingTheNativeCounter() {
        String original = level("upperLetter", "");
        String expected = original.replace("</w:lvl>", "<w:rPr>" + FACE + "</w:rPr></w:lvl>");
        String actual = correction().applied(original);
        assertEquals(expected, actual);
        assertEquals(actual, correction().applied(actual));
    }

    @Test
    void addsFontsBeforeExistingRunProperties() {
        String original = level("upperRoman", "<w:rPr><w:b /></w:rPr>");
        assertEquals(original.replace("<w:rPr>", "<w:rPr>" + FACE), correction().applied(original));
    }

    @Test
    void usesAnExplicitNumberFontInsteadOfTheBodyStyle() {
        String original = level("decimal", "<w:rPr><w:rFonts w:ascii=\"Georgia\" /></w:rPr>");
        assertEquals(original, correction().applied(original));
        String embedded = original.replace("Georgia", "Example Serif");
        assertTrue(correction().applied(embedded).contains(FACE));
    }

    @Test
    void leavesBulletAndNonLatinGlyphFallbacksUntouched() {
        for (String scheme : new String[] {"bullet", "chosung", "hebrew1", "ideographDigital"}) {
            String original = level(scheme, "");
            assertEquals(original, correction().applied(original));
        }
    }

    @Test
    void leavesReferencesWithoutCompanionFontsUntouched() {
        NumberingFontAliases empty = new NumberingFontAliases(
            new StyleFonts(""), new FontAliases(new DocxArchive(Map.of()))
        );
        String original = level("decimal", "");
        assertEquals(original, empty.applied(original));
    }
}
