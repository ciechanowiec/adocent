package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Readings of a converted document part that the tests of boxed blocks and breaks share.
 */
@UtilityClass
final class WordReading {

    /**
     * Finds the first paragraph whose text starts as given.
     *
     * @param xml     the document part
     * @param content how the text of the paragraph starts
     * @return the paragraph, measured
     */
    static CodeBlockArea paragraph(String xml, String content) {
        return CodeBlockArea.in(xml).stream().filter(area -> area.text().startsWith(content)).findFirst()
            .orElseThrow();
    }

    /**
     * Reads the text of every paragraph that says something, in order.
     *
     * @param xml the document part
     * @return the texts of its paragraphs
     */
    static List<String> text(String xml) {
        return CodeBlockArea.in(xml).stream().map(CodeBlockArea::text).filter(value -> !value.isEmpty()).toList();
    }

    /**
     * Reads the text of every paragraph of one element that says something, in order.
     *
     * @param element the element, such as a cell
     * @return the texts of its paragraphs
     */
    static List<String> texts(Element element) {
        List<String> texts = new ArrayList<>();
        for (int index = 0; index < element.getElementsByTagName("w:p").getLength(); index++) {
            String text = element.getElementsByTagName("w:p").item(index).getTextContent();
            if (!text.isEmpty()) {
                texts.add(text);
            }
        }
        return texts;
    }

    /**
     * Finds the nearest element of one name that holds a node, the node itself included.
     *
     * @param node the node to start from
     * @param name the name of the element
     * @return the element
     */
    static Element ancestor(Node node, String name) {
        return name.equals(node.getNodeName()) ? (Element) node
            : ancestor(Optional.ofNullable(node.getParentNode()).orElseThrow(), name);
    }

    /**
     * Reads the left indentation a paragraph declares for itself.
     *
     * @param paragraph the paragraph
     * @return its left indentation, or nothing where it declares none
     */
    static int left(CodeBlockArea paragraph) {
        return Optional.ofNullable(paragraph.paragraph().getElementsByTagName("w:ind").item(0))
            .map(Element.class::cast).map(value -> value.getAttribute("w:left"))
            .filter(value -> !value.isEmpty()).map(Integer::valueOf).orElse(0);
    }
}
