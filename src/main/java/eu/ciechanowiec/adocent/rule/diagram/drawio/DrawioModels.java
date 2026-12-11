package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.message.DiagramDrawioReasonMessage;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Raw graph models and explicit expanded or compressed mxfile pages.
 *
 * @param budget boundaries shared across all pages
 */
record DrawioModels(DrawioBudget budget) {

    private static final int PAGES = 100;

    DrawioAssessment assessed(String xml) {
        try {
            Element root = new DrawioXml(this.budget()).root(xml);
            DrawioAssessment result = switch (root.getTagName()) {
                case "mxGraphModel" -> this.graph("1", root);
                case "mxfile" -> this.pages(root);
                case null, default -> new DrawioAssessment(false, List.of());
            };
            this.budget().tick();
            return result;
        } catch (DrawioMalformedException exception) {
            return DrawioAssessment.malformed(Optional.empty(), exception);
        }
    }

    private DrawioAssessment pages(Element file) {
        List<Element> pages = DrawioXml.children(file, "diagram");
        DrawioBudget.atMost(pages.size(), PAGES, "pages");
        List<DrawioAssessment> results = IntStream.range(0, pages.size())
            .mapToObj(index -> this.page(pages.get(index), index + 1)).toList();
        return new DrawioAssessment(
            !pages.isEmpty() && results.stream().allMatch(DrawioAssessment::supported),
            results.stream().flatMap(result -> result.issues().stream()).toList()
        );
    }

    private DrawioAssessment page(Element page, int index) {
        String id = page.hasAttribute("id") ? page.getAttribute("id") : Integer.toString(index);
        DrawioBudget.identifier(id);
        try {
            return this.graph(id, this.model(page));
        } catch (DrawioMalformedException exception) {
            return DrawioAssessment.malformed(Optional.of(id), exception);
        }
    }

    private Element model(Element page) {
        List<Element> contents = DrawioXml.children(page);
        if (contents.isEmpty()) {
            return new DrawioXml(this.budget()).root(new DrawioText(this.budget()).page(page.getTextContent()));
        }
        if (contents.size() != 1 || directText(page)) {
            throw new DrawioMalformedException(DiagramDrawioReasonMessage.PAGE_PAYLOADS);
        }
        return contents.getFirst();
    }

    private DrawioAssessment graph(String id, Element model) {
        return "mxGraphModel".equals(model.getTagName())
            ? new DrawioGraph(id, model, this.budget()).assessed() : new DrawioAssessment(false, List.of());
    }

    private static boolean directText(Node parent) {
        NodeList nodes = parent.getChildNodes();
        return IntStream.range(0, nodes.getLength()).mapToObj(nodes::item)
            .filter(node -> node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE)
            .anyMatch(node -> !node.getTextContent().isBlank());
    }
}
