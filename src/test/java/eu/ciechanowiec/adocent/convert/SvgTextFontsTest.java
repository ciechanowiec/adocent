package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSDocument;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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

    /*
     * The tag a PDF writer puts before the name of a font it embeds only a subset of.
     */
    private static final Pattern SUBSET = Pattern.compile("^[0-9A-Za-z]{6}\\+");

    private static final String INSTALLED = "Arial, Helvetica Neue, DejaVu Sans, Liberation Sans, Noto Sans";

    private static final String DOCUMENT = """
        = Pictures

        The picture below is labelled.

        image::labelled.svg[A labelled box,width=40%]
        """;

    @Test
    void setsSvgTextInTheSameFontsWhateverFamiliesAreInstalled(@TempDir Path asked, @TempDir Path absent) {
        Path labelled = converted(asked, INSTALLED);
        Set<String> nowhere = fonts(converted(absent, "Adocent Absent Face"));
        assertEquals(nowhere, fonts(labelled));
        assertTrue(text(labelled).contains(LABEL), text(labelled));
    }

    @Test
    void setsSvgTextInAFamilyTheThemeDeclares(@TempDir Path root) {
        Set<String> fonts = fonts(converted(root, "Source Code Pro"));
        assertTrue(fonts.stream().anyMatch(name -> name.startsWith("SourceCodePro")), fonts.toString());
    }

    /*
     * Converts the document, whose picture asks for the given families, and answers with the PDF.
     */
    private static Path converted(Path root, String families) {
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
        new ConversionRun(ProjectRuleSet.of(root), input).produced(List.of(OutputFormat.PDF));
        return input.value().resolveSibling("document.pdf");
    }

    /*
     * The names of the fonts the PDF embeds or names, without the prefix that marks a subset.
     */
    @SneakyThrows
    private static Set<String> fonts(Path pdf) {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return fonts(document.getDocument());
        }
    }

    private static Set<String> fonts(COSDocument structure) {
        return List.copyOf(structure.getXrefTable().keySet()).stream()
            .map(key -> structure.getObjectFromPool(key).getObject())
            .filter(COSDictionary.class::isInstance)
            .map(COSDictionary.class::cast)
            .filter(dictionary -> COSName.FONT.equals(dictionary.getCOSName(COSName.TYPE)))
            .map(SvgTextFontsTest::named)
            .collect(Collectors.toCollection(TreeSet::new));
    }

    private static String named(COSDictionary font) {
        return SUBSET.matcher(font.getNameAsString(COSName.BASE_FONT, "")).replaceFirst("");
    }

    @SneakyThrows
    private static String text(Path pdf) {
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
