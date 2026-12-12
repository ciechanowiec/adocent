package eu.ciechanowiec.adocent.convert.docx;

import static eu.ciechanowiec.adocent.convert.docx.WordReading.ancestor;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.paragraph;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.text;
import static eu.ciechanowiec.adocent.convert.docx.WordReading.texts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;

/**
 * Writer output in which every sidebar stands in a thin unfilled box with its title inside it.
 */
class SidebarBoxesTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final String SOURCE = "sidebar-boxes";

    private static final String VALUE = "w:val";

    private static final List<String> BODIES = List.of(
        "Sidebar text that runs long", "An untitled sidebar.", "An attached sidebar."
    );

    @Test
    void enclosesEverySidebarInAThinQuietLineWithoutAFill(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        BODIES.forEach(body -> assertEnclosed(xml, body));
        assertFalse(xml.contains("adocentbox"), xml);
    }

    private static void assertEnclosed(String xml, String body) {
        Element table = ancestor(paragraph(xml, body).paragraph(), "w:tbl");
        Element borders = (Element) table.getElementsByTagName("w:tblBorders").item(0);
        for (String side : List.of("w:top", "w:left", "w:bottom", "w:right")) {
            Element line = (Element) borders.getElementsByTagName(side).item(0);
            assertEquals("single", line.getAttribute(VALUE), body + side);
            assertEquals("B4C1D4", line.getAttribute("w:color"), body + side);
        }
        assertEquals(0, ancestor(paragraph(xml, body).paragraph(), "w:tc").getElementsByTagName("w:shd").getLength());
    }

    @Test
    void opensATitledSidebarWithItsTitleKeptWithItsText(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        Element title = paragraph(xml, "A titled sidebar").paragraph();
        assertEquals("Caption", ((Element) title.getElementsByTagName("w:pStyle").item(0)).getAttribute(VALUE));
        assertEquals(1, title.getElementsByTagName("w:keepNext").getLength());
        assertEquals(
            List.of(
                "A titled sidebar",
                "Sidebar text that runs long enough to wrap onto a second line inside the box it stands in.",
                "A sidebar bullet."
            ), texts(ancestor(title, "w:tc"))
        );
    }

    @Test
    void alignsAnAttachedSidebarWithItsParentText(@TempDir Path root) {
        String xml = new ConversionFixture(root, SOURCE).formatted().text(DOCUMENT);
        Element table = ancestor(paragraph(xml, "An attached sidebar.").paragraph(), "w:tbl");
        Element indent = (Element) table.getElementsByTagName("w:tblInd").item(0);
        Element margin = (Element) ((Element) table.getElementsByTagName("w:tblCellMar").item(0))
            .getElementsByTagName("w:left").item(0);
        Element parent = (Element) paragraph(xml, "Numbered parent text.").paragraph()
            .getElementsByTagName("w:ind").item(0);
        assertEquals(
            Integer.parseInt(parent.getAttribute("w:left")),
            Integer.parseInt(indent.getAttribute("w:w")) - Integer.parseInt(margin.getAttribute("w:w"))
        );
    }

    @Test
    void preservesEveryWordOfTheConvertedDocument(@TempDir Path root) {
        ConversionFixture fixture = new ConversionFixture(root, SOURCE);
        String original = DocxArchive.read(fixture.archive()).text(DOCUMENT);
        String written = fixture.formatted().text(DOCUMENT);
        assertEquals(text(original), text(written));
        assertTrue(text(written).contains("Outside after."));
    }
}
