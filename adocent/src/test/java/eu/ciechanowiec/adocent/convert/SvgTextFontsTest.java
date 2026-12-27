package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.WrittenPdf;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Text drawn in an SVG picture of a PDF export is set in a font the conversion carries, whatever
 * fonts are installed on the machine.
 *
 * <p>The SVG renderer the PDF backend draws with looks for a family it does not know among the fonts
 * installed on the machine, unless its list of font directories is empty. The PDF backend empties that
 * list when it loads, which is what keeps a PDF exported on one machine the same as one exported on
 * another. The families the picture asks for here are ones macOS, Linux and the font packages of a
 * Linux distribution commonly install, and the export is compared with one whose picture asks for a
 * family no machine has: both are set in the same fonts. A family the theme declares is still found.
 */
class SvgTextFontsTest {

    private static final String LABEL = "Gateway";

    private static final String INSTALLED = "Arial, Helvetica Neue, DejaVu Sans, Liberation Sans, Noto Sans";

    private static final String DOCUMENT = """
        = Pictures

        The picture below is labelled.

        image::labelled.svg[A labelled box,width=40%]
        """;

    @Test
    void setsSvgTextInTheSameFontsWhateverFamiliesAreInstalled(@TempDir Path asked, @TempDir Path absent) {
        WrittenPdf labelled = converted(asked, INSTALLED);
        Set<String> nowhere = converted(absent, "Adocent Absent Face").fonts();
        assertEquals(nowhere, labelled.fonts());
        assertTrue(labelled.text().contains(LABEL), labelled.text());
    }

    @Test
    void setsSvgTextInAFamilyTheThemeDeclares(@TempDir Path root) {
        Set<String> fonts = converted(root, "Source Code Pro").fonts();
        assertTrue(fonts.stream().anyMatch(name -> name.startsWith("SourceCodePro")), fonts.toString());
    }

    /*
     * Converts the document, whose picture asks for the given families, and answers with the PDF.
     */
    private static WrittenPdf converted(Path root, String families) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        workspace.written(
            "labelled.svg",
            """
                <svg xmlns="http://www.w3.org/2000/svg" width="200" height="60" viewBox="0 0 200 60">
                  <rect x="1" y="1" width="198" height="58" fill="none" stroke="black"/>
                  <text x="20" y="38" font-family="%s" font-size="20">%s</text>
                </svg>
                """.formatted(families, LABEL)
        );
        SafePath input = workspace.written(DOCUMENT);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(List.of(OutputFormat.PDF), OutputPlacement.beside());
        return new WrittenPdf(input.value().resolveSibling("document.pdf"));
    }
}
