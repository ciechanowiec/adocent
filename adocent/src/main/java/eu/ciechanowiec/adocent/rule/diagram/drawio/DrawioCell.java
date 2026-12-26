package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.w3c.dom.Element;

/**
 * A page-local identity and its cell, with wrapper and cell normalized only once.
 *
 * @param id      the declared identity
 * @param element the original cell attributes and geometry
 */
record DrawioCell(String id, Element element) {

    private static final String CELL = "mxCell";

    private static final String ID = "id";

    static Optional<DrawioCell> from(Element wrapper) {
        if (CELL.equals(wrapper.getTagName())) {
            return identified(wrapper.getAttribute(ID), wrapper);
        }
        return wrapped(wrapper);
    }

    private static Optional<DrawioCell> wrapped(Element wrapper) {
        List<Element> cells = DrawioXml.children(wrapper, CELL);
        if (cells.size() != 1) {
            return Optional.empty();
        }
        Element cell = cells.getFirst();
        Element identified = wrapper.hasAttribute(ID) ? wrapper : cell;
        String identity = identified.getAttribute(ID);
        if (wrapper.hasAttribute(ID) && cell.hasAttribute(ID) && !identity.equals(cell.getAttribute(ID))) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.CELL_IDENTIFIERS);
        }
        return identified(identity, cell);
    }

    private static Optional<DrawioCell> identified(String identity, Element element) {
        DrawioBudget.identifier(identity);
        Stream.of("parent", "source", "target").map(element::getAttribute).forEach(DrawioBudget::identifier);
        return identity.isEmpty() ? Optional.empty() : Optional.of(new DrawioCell(identity, element));
    }

    Optional<String> parent() {
        return this.element().hasAttribute("parent")
            ? Optional.of(this.element().getAttribute("parent")) : Optional.empty();
    }
}
