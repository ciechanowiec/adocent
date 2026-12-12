package eu.ciechanowiec.adocent.convert.docx;

import static eu.ciechanowiec.adocent.convert.docx.WordReading.ancestor;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.left;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.paragraph;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.text;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Writer output in which every admonition opens with its coloured label beside a rule of its colour.
 */
class AdmonitionBoxesTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final String SOURCE = "admonition-boxes";

    private static final String CELL = "w:tc";

    private static final String TABLE = "w:tbl";

    private static final String VALUE = "w:val";

    private static final String COLOR = "w:color";

    private static final Map<String, String> COLORS = Map.of(
        "An inline note.", "19407C",
        "This document is a draft", "BF6900",
        "First tip paragraph.", "111111",
        "An attached admonition.", "BF0000",
        "A nested caution.", "BF3400",
        "Inside a cell.", "19407C",
        "A caution without a label.", "BF3400"
    );

    @Test
    void rulesEveryAdmonitionDownItsLeftEdgeInTheColourOfItsKindWithoutAFill(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        COLORS.forEach(
            (text, color) -> {
                Element table = ancestor(paragraph(xml, text).paragraph(), TABLE);
                Element borders = (Element) table.getElementsByTagName("w:tblBorders").item(0);
                Element left = (Element) borders.getElementsByTagName("w:left").item(0);
                assertEquals("single", left.getAttribute(VALUE), text);
                assertEquals(color, left.getAttribute(COLOR), text);
                for (String side : List.of("w:top", "w:bottom", "w:right")) {
                    assertEquals(
                        "nil", ((Element) borders.getElementsByTagName(side).item(0)).getAttribute(VALUE), text
                    );
                }
                assertEquals(
                    0, ancestor(paragraph(xml, text).paragraph(), CELL).getElementsByTagName("w:shd").getLength(), text
                );
            }
        );
        assertFalse(xml.contains("adocentbox"), xml);
    }

    @Test
    void opensEachAdmonitionWithItsBoldLabelInTheColourOfItsKindKeptWithItsText(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        Element label = paragraph(xml, "Warning").paragraph();
        assertEquals(1, label.getElementsByTagName("w:b").getLength());
        assertEquals("BF6900", ((Element) label.getElementsByTagName(COLOR).item(0)).getAttribute(VALUE));
        assertEquals(1, label.getElementsByTagName("w:keepNext").getLength());
        assertEquals(
            List.of(
                "Warning", "A titled warning", "This document is a draft and must not be treated as"
                    + " a final version."
            ), texts(ancestor(label, CELL))
        );
        Element title = paragraph(xml, "A titled warning").paragraph();
        assertEquals("Caption", ((Element) title.getElementsByTagName("w:pStyle").item(0)).getAttribute(VALUE));
        assertEquals(1, title.getElementsByTagName("w:keepNext").getLength());
        assertEquals(
            List.of("Tip", "First tip paragraph.", "A tip bullet.", "Second tip paragraph."),
            texts(ancestor(paragraph(xml, "First tip paragraph.").paragraph(), CELL))
        );
    }

    @Test
    void opensAnAdmonitionWhoseKindHasNoLabelWithItsText(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        assertEquals(
            List.of("A caution without a label."), texts(
                ancestor(paragraph(xml, "A caution without").paragraph(), CELL)
            )
        );
    }

    @Test
    void nestsAdmonitionsInExamplesAndCellsAndAlignsAnAttachedOneWithItsParentText(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        assertEquals(2, tableDepth(paragraph(xml, "A nested caution.").paragraph()));
        assertEquals(2, tableDepth(paragraph(xml, "Inside a cell.").paragraph()));
        CodeBlockArea parent = paragraph(xml, "Numbered parent text.");
        Element table = ancestor(paragraph(xml, "An attached admonition.").paragraph(), TABLE);
        Element indent = (Element) table.getElementsByTagName("w:tblInd").item(0);
        Element margin = (Element) ((Element) table.getElementsByTagName("w:tblCellMar").item(0))
            .getElementsByTagName("w:left").item(0);
        assertEquals(
            left(parent), Integer.parseInt(indent.getAttribute("w:w")) - Integer.parseInt(margin.getAttribute("w:w"))
        );
    }

    @Test
    void preservesEveryWordOfTheConvertedDocument(@TempDir Path root) {
        ConversionFixture fixture = new ConversionFixture(root, SOURCE);
        String original = DocxArchive.read(fixture.archive()).text(DOCUMENT);
        String written = fixture.formatted().text(DOCUMENT);
        assertEquals(text(original), text(written));
    }

    private static int tableDepth(Node node) {
        return (TABLE.equals(node.getNodeName()) ? 1 : 0)
            + Optional.ofNullable(node.getParentNode()).map(AdmonitionBoxesTest::tableDepth).orElse(0);
    }
}
