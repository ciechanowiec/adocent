package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Every element of the DocBook that carries an identifier, under that identifier.
 *
 * <p>A cross reference is read against these, so it finds its target wherever the target stands,
 * before or after the reference. Where two elements carry the same identifier, the first one counts.
 *
 * @param elements the elements, under their identifiers
 */
public record Targets(Map<String, Element> elements) {

    /**
     * Copies the elements so that the targets hold what they were given and nothing reaches them after.
     */
    public Targets {
        elements = Map.copyOf(elements);
    }

    /**
     * Gathers the identified elements of one document.
     *
     * @param root the element the document consists of
     * @return its targets
     */
    public static Targets of(Element root) {
        NodeList descendants = root.getElementsByTagNameNS("*", "*");
        List<Element> elements = IntStream.range(0, descendants.getLength())
            .mapToObj(index -> (Element) descendants.item(index)).toList();
        Map<String, Element> identified = new HashMap<>();
        elements.forEach(element -> Nodes.identity(element).ifPresent(name -> identified.putIfAbsent(name, element)));
        return new Targets(identified);
    }

    /**
     * Finds the element carrying one identifier.
     *
     * @param identity the identifier
     * @return the element, or nothing when no element carries it
     */
    Optional<Element> target(String identity) {
        return Optional.ofNullable(this.elements().get(identity));
    }
}
