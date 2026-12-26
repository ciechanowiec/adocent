package eu.ciechanowiec.adocent.convert.docx.wordml;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * The room around one DOCX paragraph, read without rewriting its XML.
 *
 * <p>A cell width includes its margins. Reading the nearest cell and its own table keeps a block
 * inside a nested table measured against that cell rather than against the page or an outer cell.
 * The DOCX writer can put widths in the table grid alone. Grid spans and omitted leading columns identify
 * the share of that grid a cell owns. A cell with neither width nor grid is left to office layout.
 *
 * @param paragraph the paragraph whose containing area is measured
 */
@SuppressFBWarnings(
    justification = "The paragraph is the live WordprocessingML element that the correction edits in place",
    value = "EI_EXPOSE_REP"
)
public record CodeBlockArea(Element paragraph) {

    private static final int CELL_MARGIN = 108;

    /**
     * Reads paragraphs in document order with external XML resources disabled.
     *
     * @param xml the document part
     * @return its paragraphs
     */
    public static List<CodeBlockArea> in(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Element root = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)))
                .getDocumentElement();
            return ("w:p".equals(root.getTagName()) ? List.of(root) : descendants(root, "w:p"))
                .stream().map(CodeBlockArea::new).toList();
        } catch (ParserConfigurationException | SAXException | IOException exception) {
            throw new FailedRunException("The DOCX document cannot be read to fit its code blocks", exception);
        }
    }

    /**
     * Gives the available width before paragraph indentation, in twentieths of a point.
     *
     * @return the width, or zero for an unmeasurable cell
     */
    public int width() {
        return ancestor(this.paragraph(), "w:tc").map(CodeBlockArea::cellWidth).orElse(PageArea.usable());
    }

    /**
     * Tells whether Word positions a new table within an existing cell rather than on the page.
     *
     * @return whether the paragraph is inside a table cell
     */
    public boolean inCell() {
        return ancestor(this.paragraph(), "w:tc").isPresent();
    }

    /**
     * Reads text and explicit line breaks, decoding entities through the XML parser.
     *
     * @return the original block text with tabs retained
     */
    public String text() {
        StringBuilder text = new StringBuilder();
        List<Element> contents = descendants(this.paragraph(), "w:r").stream()
            .flatMap(run -> children(run, "*").stream()).toList();
        for (Element element : contents) {
            switch (element.getTagName()) {
                case "w:t" -> text.append(element.getTextContent());
                case "w:br", "w:cr" -> text.append('\n');
                case "w:tab" -> text.append('\t');
                case null, default -> {
                }
            }
        }
        return text.toString();
    }

    private static int cellWidth(Element cell) {
        Optional<Element> properties = child(cell, "w:tcPr");
        int width = properties.flatMap(value -> child(value, "w:tcW"))
            .filter(value -> "dxa".equals(value.getAttribute("w:type")))
            .map(CodeBlockArea::amount).orElseGet(() -> gridWidth(cell));
        return Math.max(0, width - margin(cell, "left") - margin(cell, "right"));
    }

    private static int gridWidth(Element cell) {
        List<Element> columns = ancestor(cell, "w:tbl").flatMap(table -> child(table, "w:tblGrid"))
            .map(grid -> children(grid, "w:gridCol")).orElse(List.of());
        Optional<Element> row = ancestor(cell, "w:tr");
        int before = row.flatMap(value -> child(value, "w:trPr"))
            .map(properties -> count(properties, "w:gridBefore", 0)).orElse(0);
        int preceding = row.map(value -> children(value, "w:tc")).orElse(List.of()).stream()
            .takeWhile(candidate -> !candidate.isSameNode(cell)).mapToInt(CodeBlockArea::span).sum();
        int start = before + preceding;
        int span = span(cell);
        if (start < 0 || span <= 0 || (long) start + span > columns.size()) {
            return 0;
        }
        return columns.stream().skip(start).limit(span).mapToInt(CodeBlockArea::amount).sum();
    }

    private static int span(Element cell) {
        return child(cell, "w:tcPr").map(properties -> count(properties, "w:gridSpan", 1)).orElse(1);
    }

    private static int count(Node properties, String name, int absent) {
        return child(properties, name).map(element -> Integer.valueOf(element.getAttribute("w:val"))).orElse(absent);
    }

    private static int margin(Element cell, String side) {
        Optional<Element> direct = child(cell, "w:tcPr").flatMap(value -> child(value, "w:tcMar"));
        Optional<Element> table = ancestor(cell, "w:tbl").flatMap(value -> child(value, "w:tblPr"))
            .flatMap(value -> child(value, "w:tblCellMar"));
        return direct.flatMap(value -> child(value, "w:" + side))
            .or(() -> table.flatMap(value -> child(value, "w:" + side)))
            .map(CodeBlockArea::amount).orElse(CELL_MARGIN);
    }

    private static int amount(Element element) {
        String value = element.getAttribute("w:w");
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    private static Optional<Element> ancestor(Node node, String name) {
        Optional<Node> parent = Optional.ofNullable(node.getParentNode());
        if (parent.isEmpty() || !(parent.orElseThrow() instanceof Element element)) {
            return Optional.empty();
        }
        return name.equals(element.getTagName()) ? Optional.of(element) : ancestor(element, name);
    }

    private static Optional<Element> child(Node node, String name) {
        return children(node, name).stream().findFirst();
    }

    private static List<Element> children(Node node, String name) {
        NodeList children = node.getChildNodes();
        return IntStream.range(0, children.getLength()).mapToObj(children::item)
            .filter(Element.class::isInstance).map(Element.class::cast)
            .filter(element -> "*".equals(name) || name.equals(element.getTagName())).toList();
    }

    private static List<Element> descendants(Element element, String name) {
        NodeList nodes = element.getElementsByTagName(name);
        return IntStream.range(0, nodes.getLength()).mapToObj(nodes::item).map(Element.class::cast).toList();
    }
}
