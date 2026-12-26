package eu.ciechanowiec.adocent.convert.docx.numbering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Numbering aliases resolve only to embedded faces and respect script and theme choices.
 */
class FontAliasesTest {

    private static final String FAMILY = "Example Serif";

    private static final String LITERAL = "<w:rFonts w:ascii=\"Example Serif\" />";

    private static final String THEMED = "<w:rFonts w:asciiTheme=\"majorHAnsi\" />";

    private static final String ALIAS = "Example Serif_EmbeddedFont";

    private static final String EMBEDDED = "<w:embedRegular r:id=\"face\" />";

    private static String entry(String family, String content) {
        return "<w:font w:name=\"" + family + "_EmbeddedFont\">" + content + "</w:font>";
    }

    private static FontAliases aliases(String fonts, String theme) {
        DocxArchive archive = new DocxArchive(Map.of())
            .with("word/fontTable.xml", fonts).with("word/theme/theme1.xml", theme);
        return new FontAliases(archive);
    }

    @Test
    void selectsAnEmbeddedCompanionAndRemainsStableWhenAppliedAgain() {
        FontAliases aliases = aliases(entry(FAMILY, EMBEDDED), "");
        String chosen = aliases.applied(LITERAL);
        assertEquals("<w:rFonts w:ascii=\"" + ALIAS + "\" />", chosen);
        assertEquals(chosen, aliases.applied(chosen));
    }

    @Test
    void retainsOrdinaryCustomFontsAndUnembeddedAliases() {
        assertEquals(LITERAL, aliases("", "").applied(LITERAL));
        assertEquals(LITERAL, aliases(entry(FAMILY, "<w:family w:val=\"roman\" />"), "").applied(LITERAL));
        String longName = "An exceptionally long serif name";
        String fonts = "<w:rFonts w:ascii=\"" + longName + "\" />";
        assertEquals(fonts, aliases(entry(longName, EMBEDDED), "").applied(fonts));
    }

    @Test
    void resolvesEachThemeScriptAndDiscardsAnOverriddenLiteralFont() {
        String theme = "<a:majorFont><a:latin typeface=\"Example Serif\" />"
            + "<a:ea typeface=\"Example Serif\" /><a:cs typeface=\"Example Serif\" /></a:majorFont>";
        String fonts = "<w:rFonts w:hint=\"default\" w:ascii=\"Ignored\" w:asciiTheme=\"majorHAnsi\""
            + " w:hAnsiTheme=\"majorAscii\" w:eastAsiaTheme=\"majorEastAsia\" w:cstheme=\"majorBidi\" />";
        String result = aliases(entry(FAMILY, EMBEDDED), theme).applied(fonts);
        for (String script : new String[] {"ascii", "hAnsi", "eastAsia", "cs"}) {
            assertTrue(result.contains("w:" + script + "=\"" + ALIAS + "\""), result);
        }
        assertTrue(result.contains("w:hint=\"default\""), result);
        assertFalse(result.contains("Ignored"), result);
        assertFalse(result.contains("Theme"), result);
        assertFalse(result.contains("cstheme"), result);
    }

    @Test
    void doesNotBorrowAFontFromAnotherThemeGroupOrAnUnknownThemeReference() {
        FontAliases aliases = aliases(
            entry(FAMILY, EMBEDDED),
            "<a:majorFont></a:majorFont><a:minorFont><a:latin typeface=\"Example Serif\" /></a:minorFont>"
        );
        assertEquals(THEMED, aliases.applied(THEMED));
        String unknown = THEMED.replace("majorHAnsi", "unknown");
        assertEquals(unknown, aliases.applied(unknown));
        String missing = THEMED.replace("majorHAnsi", "majorBidi");
        assertEquals(missing, aliases.applied(missing));
    }

    @Test
    void treatsReplacementCharactersInFontNamesAsLiteralText() {
        String family = "A$ Serif";
        String fonts = "<w:rFonts w:ascii=\"" + family + "\" />";
        assertEquals(
            "<w:rFonts w:ascii=\"A$ Serif_EmbeddedFont\" />",
            aliases(entry(family, EMBEDDED), "").applied(fonts)
        );
    }
}
