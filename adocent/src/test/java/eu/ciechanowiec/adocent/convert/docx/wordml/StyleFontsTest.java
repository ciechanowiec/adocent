package eu.ciechanowiec.adocent.convert.docx.wordml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Heading numbering follows the reference document's font choices for every script.
 */
class StyleFontsTest {

    private static final String FIRST = "Heading1";

    private static final String BASE = "BaseHeading";

    private static final String GEORGIA = "w:ascii=\"Georgia\" w:hAnsi=\"Georgia\"";

    private static final String THEME = "w:asciiTheme=\"majorHAnsi\" w:hAnsiTheme=\"majorHAnsi\"";

    private static final String ARIAL = "w:ascii=\"Arial\"";

    private static final String PARENT = "<w:basedOn w:val=\"BaseHeading\" />";

    private static String fonts(String attributes) {
        return "<w:rFonts " + attributes + " />";
    }

    private static String style(String name, String content) {
        return "<w:style w:type=\"paragraph\" w:styleId=\"" + name + "\">" + content + "</w:style>";
    }

    @Test
    void keepsEachHeadingLevelsOwnFont() {
        StyleFonts chosen = new StyleFonts(
            style(FIRST, fonts(GEORGIA)) + style("Heading2", fonts(ARIAL))
        );
        assertEquals(List.of(fonts(GEORGIA), fonts(ARIAL)), List.of(chosen.of(FIRST), chosen.of("Heading2")));
    }

    @Test
    void carriesThemeFontReferencesWithoutReplacingThemWithAHouseFont() {
        assertEquals(fonts(THEME), new StyleFonts(style(FIRST, fonts(THEME))).of(FIRST));
    }

    @Test
    void inheritsFontsThroughTheHeadingStyleChain() {
        String styles = style(FIRST, PARENT) + style(BASE, fonts(GEORGIA));
        assertEquals(fonts(GEORGIA), new StyleFonts(styles).of(FIRST));
    }

    @Test
    void keepsALocalFontAheadOfAnInheritedThemeReference() {
        String styles = style(FIRST, PARENT + fonts(GEORGIA)) + style(BASE, fonts(THEME));
        assertEquals(fonts(GEORGIA), new StyleFonts(styles).of(FIRST));
    }

    @Test
    void prefersTheThemeWhenOneDeclarationAlsoNamesAnExplicitFont() {
        String styles = style(FIRST, fonts(GEORGIA + " " + THEME));
        assertEquals(fonts(THEME), new StyleFonts(styles).of(FIRST));
    }

    @Test
    void resolvesScriptFontsIndependentlyAcrossTheStyleChain() {
        String scripts = "w:eastAsia=\"Yu Mincho\" w:cstheme=\"majorBidi\"";
        String styles = style(FIRST, PARENT + fonts(scripts)) + style(BASE, fonts(GEORGIA));
        assertEquals(fonts(GEORGIA + " " + scripts), new StyleFonts(styles).of(FIRST));
    }

    @Test
    void readsTheDocumentDefaultsWhenTheHeadingDoesNotDeclareAFont() {
        String defaults = "<w:docDefaults><w:rPrDefault><w:rPr>" + fonts(GEORGIA)
            + "</w:rPr></w:rPrDefault></w:docDefaults>";
        assertEquals(fonts(GEORGIA), new StyleFonts(defaults + style(FIRST, "")).of(FIRST));
    }

    @Test
    void leavesAnUnspecifiedFontUnspecifiedEvenWhenTheStyleChainCycles() {
        String cycle = style(FIRST, PARENT) + style(BASE, "<w:basedOn w:val=\"Heading1\" />");
        assertEquals(List.of("", ""), List.of(new StyleFonts("").of(FIRST), new StyleFonts(cycle).of(FIRST)));
    }
}
