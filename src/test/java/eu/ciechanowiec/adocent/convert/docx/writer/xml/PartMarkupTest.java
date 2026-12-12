package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/**
 * Markup read from a reference document is written back the way a part of the archive carries it.
 */
class PartMarkupTest {

    private static final String MAIN = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"";

    @Test
    void writesDeclarationsByPrefixAndAttributesByNamespaceAndName() {
        Element element = tree(
            "<w:style xmlns:x=\"urn:x\" " + MAIN + " xmlns:w14=\"http://schemas.microsoft.com/office/word/2010/wordml\""
                + " x:mm=\"3\" xml:space=\"preserve\" w:type=\"t\" w14:zz=\"1\" w:aa=\"2\" plain=\"p\"/>"
        );
        assertEquals(
            "<w:style xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
                + " xmlns:w14=\"http://schemas.microsoft.com/office/word/2010/wordml\" xmlns:x=\"urn:x\""
                + " plain=\"p\" w14:zz=\"1\" w:aa=\"2\" w:type=\"t\" xml:space=\"preserve\" x:mm=\"3\" />",
            PartMarkup.compact(element)
        );
    }

    @Test
    void writesTextAsItStandsEscapedAndDropsProcessingInstructions() {
        Element element = tree("<w:r " + MAIN + ">\n  <w:t a=\"&apos;\">x &amp; <![CDATA[<y>]]></w:t><?pi z?>\n</w:r>");
        assertEquals(
            "<w:r " + MAIN + ">\n  <w:t a=\"&#39;\">x &amp; &lt;y&gt;</w:t>\n</w:r>", PartMarkup.compact(element)
        );
    }

    @Test
    void laysOutElementsOverLinesIndentingEachLineOfTheirTexts() {
        Element element = tree(
            "<w:sectPr " + MAIN + "><w:a w:val=\"1\"/><w:b>\n  <w:c/>\n</w:b><w:t>one\ntwo</w:t></w:sectPr>"
        );
        assertEquals(
            "<w:sectPr " + MAIN + ">\n  <w:a w:val=\"1\" />\n  <w:b>\n    \n      \n    <w:c />\n    \n    \n"
                + "  </w:b>\n  <w:t>one\ntwo</w:t>\n</w:sectPr>",
            PartMarkup.laidOut(element, "")
        );
    }

    private static Element tree(String markup) {
        return XmlTree.root(markup.getBytes(StandardCharsets.UTF_8), "markup of the test");
    }
}
