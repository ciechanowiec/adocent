package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;

/**
 * What a DocBook element holds and carries, read off the tree.
 *
 * <p>An attribute that is present but empty is read as absent, because an empty role, identifier or
 * label says nothing a reader could act on.
 */
@UtilityClass
public final class Nodes {

    private static final String XML = "http://www.w3.org/XML/1998/namespace";

    private static final String XLINK = "http://www.w3.org/1999/xlink";

    /**
     * Gives every node a node holds, in order.
     *
     * @param parent the node
     * @return the nodes it holds
     */
    public static List<Node> children(Node parent) {
        NodeList nodes = parent.getChildNodes();
        return IntStream.range(0, nodes.getLength()).mapToObj(nodes::item).toList();
    }

    /**
     * Gives every element an element holds, in order.
     *
     * @param parent the element
     * @return the elements it holds
     */
    public static List<Element> elements(Element parent) {
        return children(parent).stream().filter(Element.class::isInstance).map(Element.class::cast).toList();
    }

    /**
     * Finds the first element of one name an element holds.
     *
     * @param parent the element
     * @param name   the local name of the element to find
     * @return the element, or nothing when the parent holds none of that name
     */
    public static Optional<Element> child(Element parent, String name) {
        return elements(parent).stream().filter(element -> name.equals(element.getLocalName())).findFirst();
    }

    /**
     * Gives the text an element holds directly, without the text of the elements inside it.
     *
     * @param element the element
     * @return its own text
     */
    public static String ownText(Element element) {
        StringBuilder text = new StringBuilder();
        children(element).stream().filter(Text.class::isInstance).map(Text.class::cast)
            .forEach(node -> text.append(node.getData()));
        return text.toString();
    }

    /**
     * Reads one attribute without a namespace.
     *
     * @param element the element
     * @param name    the name of the attribute
     * @return the value, or nothing when the attribute is absent or empty
     */
    public static Optional<String> attribute(Element element, String name) {
        return Optional.of(element.getAttribute(name)).filter(value -> !value.isEmpty());
    }

    /**
     * Reads the identifier of an element.
     *
     * @param element the element
     * @return the identifier, or nothing when the element carries none
     */
    public static Optional<String> identity(Element element) {
        return Optional.of(element.getAttributeNS(XML, "id")).filter(value -> !value.isEmpty());
    }

    /**
     * Reads the address an element links to.
     *
     * @param element the element
     * @return the address, or nothing when the element links to none
     */
    public static Optional<String> address(Element element) {
        return Optional.of(element.getAttributeNS(XLINK, "href")).filter(value -> !value.isEmpty());
    }
}
