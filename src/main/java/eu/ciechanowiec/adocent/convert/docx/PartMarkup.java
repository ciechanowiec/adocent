package eu.ciechanowiec.adocent.convert.docx;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.xml.XMLConstants;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.Text;

/**
 * Markup read from a reference document, written back the way a part of the archive carries it.
 *
 * <p>An element is written with its namespace declarations first, ordered by prefix, and its other
 * attributes after them, ordered by namespace and then by local name. An element holding nothing is
 * closed by a slash after a space. Every piece of text is written as it stands, whitespace included,
 * and escaped. Whatever else a tree holds, such as a processing instruction, is not written. Markup may be written
 * on one line, keeping the text it holds, or laid out over lines, one level of two spaces for each
 * element it stands inside.
 */
@UtilityClass
final class PartMarkup {

    private static final String LEVEL = "  ";

    private static final String NEWLINE = "\n";

    /**
     * Writes an element on one line.
     *
     * @param element the element
     * @return its markup
     */
    static String compact(Element element) {
        List<Node> children = Nodes.children(element);
        String opening = opening(element);
        return children.isEmpty() ? opening + " />"
            : opening + ">" + children.stream().map(PartMarkup::compactNode).collect(Collectors.joining())
                + closing(element);
    }

    private static String compactNode(Node node) {
        return switch (node) {
            case Element element -> compact(element);
            case Text text -> XmlText.escaped(text.getData());
            case null, default -> "";
        };
    }

    /**
     * Writes an element laid out over lines.
     *
     * <p>An element holding one piece of text alone is written on one line. Any other element holding
     * something opens and closes on lines of its own, with each of its elements and texts on lines of
     * its own between them, one level further in, and each line a text holds indented to that level.
     *
     * @param element the element
     * @param indent  the indentation of the element
     * @return its markup
     */
    static String laidOut(Element element, String indent) {
        List<Node> children = Nodes.children(element).stream().filter(PartMarkup::written).toList();
        String opening = indent + opening(element);
        return children.isEmpty() ? opening + " />" : opening + ">" + content(element, children, indent);
    }

    private static String content(Element element, List<Node> children, String indent) {
        String inner = indent + LEVEL;
        return children.size() == 1 && children.getFirst() instanceof Text text
            ? XmlText.escaped(text.getData()) + closing(element)
            : NEWLINE + children.stream().map(child -> laidOutNode(child, inner) + NEWLINE)
                .collect(Collectors.joining()) + indent + closing(element);
    }

    private static boolean written(Node node) {
        return node instanceof Element || node instanceof Text;
    }

    private static String laidOutNode(Node node, String indent) {
        return node instanceof Element element ? laidOut(element, indent)
            : indent + XmlText.escaped(node.getNodeValue()).replace(NEWLINE, NEWLINE + indent);
    }

    private static String opening(Element element) {
        List<Attr> attributes = attributes(element);
        String declared = attributes.stream().filter(PartMarkup::declaration)
            .sorted(Comparator.comparing(attribute -> attribute.getLocalName()))
            .map(PartMarkup::attribute).collect(Collectors.joining());
        String carried = attributes.stream().filter(attribute -> !declaration(attribute))
            .sorted(Comparator.comparing(PartMarkup::namespace).thenComparing(Attr::getLocalName))
            .map(PartMarkup::attribute).collect(Collectors.joining());
        return "<" + element.getNodeName() + declared + carried;
    }

    private static List<Attr> attributes(Element element) {
        NamedNodeMap attributes = element.getAttributes();
        return IntStream.range(0, attributes.getLength()).mapToObj(index -> (Attr) attributes.item(index)).toList();
    }

    private static boolean declaration(Attr attribute) {
        return XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(attribute.getNamespaceURI());
    }

    private static String namespace(Attr attribute) {
        return Optional.ofNullable(attribute.getNamespaceURI()).orElse("");
    }

    private static String attribute(Attr attribute) {
        return " %s=\"%s\"".formatted(attribute.getName(), XmlText.escaped(attribute.getValue()));
    }

    private static String closing(Element element) {
        return "</" + element.getNodeName() + ">";
    }
}
