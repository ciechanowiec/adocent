package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.ProcessingInstruction;
import org.w3c.dom.Text;

/**
 * The members of a DocBook element that holds nothing but members of a few kinds, such as the items
 * of a list or the entries of a list of definitions.
 *
 * <p>The title of the element, the whitespace between its members and the processing instructions
 * the conversion takes care of by other means are passed over. Anything else the element holds stops
 * the conversion with an error naming it, rather than being dropped.
 */
@UtilityClass
final class Members {

    private static final String TITLE = "title";

    /**
     * Gives the members of an element.
     *
     * @param parent the element
     * @param names  the local names its members may have
     * @return the members, in order
     */
    static List<Element> of(Element parent, Set<String> names) {
        List<Element> members = new ArrayList<>();
        for (Node node : Nodes.children(parent)) {
            member(parent, names, node).ifPresent(members::add);
        }
        return members;
    }

    /*
     * Reads one node of the element as a member, as nothing when it may stand between members, or
     * refuses it.
     */
    private static Optional<Element> member(Element parent, Set<String> names, Node node) {
        if (node instanceof Element element && names.contains(element.getLocalName())) {
            return Optional.of(element);
        }
        if (passed(node)) {
            return Optional.empty();
        }
        throw new FailedRunException(
            "The DOCX writer cannot convert the DocBook %s inside <%s>".formatted(
                described(node), parent.getLocalName()
            )
        );
    }

    private static boolean passed(Node node) {
        return titled(node) || blank(node) || passedInstruction(node);
    }

    private static boolean titled(Node node) {
        return node instanceof Element element && TITLE.equals(element.getLocalName());
    }

    private static boolean blank(Node node) {
        return node instanceof Text text && text.getData().isBlank();
    }

    private static boolean passedInstruction(Node node) {
        return node instanceof ProcessingInstruction instruction && Instructions.passed(instruction);
    }

    private static String described(Node node) {
        return node instanceof Element element ? "element <%s>".formatted(element.getLocalName())
            : Instructions.described(node);
    }
}
