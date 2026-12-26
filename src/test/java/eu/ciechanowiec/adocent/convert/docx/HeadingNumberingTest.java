package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.numbering.HeadingNumbering;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.StyleFonts;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The font of a section number is stated on the numbering symbol, independently of its heading text.
 */
class HeadingNumberingTest {

    private static final int STYLED_LEVELS = 6;

    private static final int NUMBERED_LEVELS = 9;

    private static final String HEADING_FACE = "w:ascii=\"Playfair Lining_EmbeddedFont\"";

    private static final Pattern DEFINITION = Pattern.compile(
        "<w:abstractNum w:abstractNumId=\"9991\">.*?</w:abstractNum>", Pattern.DOTALL
    );

    private static final Pattern LEVEL = Pattern.compile("<w:lvl ");

    private static final Pattern FONTS = Pattern.compile("<w:rFonts[^>]*>");

    @Test
    void writesTheBundledHeadingFontIntoEveryStyledNumberingLevel(@TempDir Path root) {
        Path reference = ConvertWorkspace.at(root).resources().reference();
        DocxArchive copied = DocxArchive.read(reference);
        Path output = root.resolve("headings.docx");
        copied.with("word/numbering.xml", "<w:numbering xmlns:w=\"w\"></w:numbering>").writtenTo(output);
        new DocxFormatting(output).applied();
        DocxArchive formatted = DocxArchive.read(output);
        String definition = DEFINITION.matcher(formatted.text("word/numbering.xml")).results()
            .findFirst().orElseThrow().group();
        assertEquals(
            STYLED_LEVELS, Pattern.compile(Pattern.quote(HEADING_FACE)).matcher(definition).results().count()
        );
        assertEquals(
            NUMBERED_LEVELS, LEVEL.matcher(definition).results().count()
        );
        assertFalse(definition.contains("numForm"), definition);
        assertTrue(formatted.text("word/theme/theme1.xml").contains("typeface=\"Playfair Lining\""));
        assertTrue(formatted.text("word/numbering.xml").contains("w:ascii=\"Source Serif 4_EmbeddedFont\""));
        assertTrue(
            formatted.text("word/numbering.xml").contains(
                "<w:num w:numId=\"9001\"><w:abstractNumId w:val=\"9991\" /></w:num>"
            )
        );
        assertEquals(copied.text("word/fontTable.xml"), formatted.text("word/fontTable.xml"));
    }

    @Test
    void givesDifferentHeadingLevelsTheirCustomReferenceFonts() {
        String styles = "<w:style w:styleId=\"Heading1\"><w:rPr>"
            + "<w:rFonts w:ascii=\"Georgia\" /></w:rPr></w:style>"
            + "<w:style w:styleId=\"Heading2\"><w:rPr>"
            + "<w:rFonts w:ascii=\"Arial\" /></w:rPr></w:style>";
        String numbered = new HeadingNumbering(new StyleFonts(styles))
            .applied("<w:numbering></w:numbering>");
        List<String> fonts = FONTS.matcher(numbered).results()
            .map(MatchResult::group).toList();
        assertEquals(List.of("<w:rFonts w:ascii=\"Georgia\" />", "<w:rFonts w:ascii=\"Arial\" />"), fonts);
    }
}
