package eu.ciechanowiec.adocent.convert;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.asciidoctor.ast.DescriptionList;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;
import org.asciidoctor.extension.Treeprocessor;

/**
 * The label of every admonition, carried into the DocBook a DOCX conversion is built out of.
 *
 * <p>An admonition is introduced by its label, which the document sets for every admonition of a
 * kind through an attribute such as {@code warning-caption}, and which one block may set for itself
 * through its {@code caption} attribute. The DocBook renderer writes the element of an admonition and
 * nothing of its label, so the label is handed over the one way the renderer carries a choice of the
 * author onto that element, which is a role. The role spells the label in hexadecimal digits, so that
 * a label in any language and of any characters reaches the DocBook as one role among the others and
 * is read back from it exactly.
 *
 * <p>Admonitions are found wherever the renderer writes them, which includes the cells of a table
 * written in AsciiDoc and the descriptions of a description list as well as nested blocks.
 */
final class AdmonitionLabels extends Treeprocessor {

    private static final String ROLE = "adocent-admonition-";

    private static final String ADMONITION = "admonition";

    private static final Pattern CARRIED = Pattern.compile("(?U)(?<![^\\s])" + ROLE + "([0-9a-f]*)(?![^\\s])");

    private static final HexFormat DIGITS = HexFormat.of();

    private final Treeprocessor preparation;

    /**
     * Labels the admonitions of a tree once it has been prepared for the DocBook route.
     *
     * @param preparation the native section and citation preparation that runs first
     */
    AdmonitionLabels(Treeprocessor preparation) {
        this.preparation = preparation;
    }

    @Override
    public Document process(Document document) {
        Document prepared = this.preparation.process(document);
        labelled(prepared);
        return prepared;
    }

    /**
     * Reads the label an admonition carries in its roles.
     *
     * @param roles the space-separated roles of the admonition's DocBook element
     * @return the label, empty where the document gives the kind no label, or nothing where none is carried
     */
    static Optional<String> label(String roles) {
        return CARRIED.matcher(roles).results().reduce((_, last) -> last)
            .map(found -> new String(DIGITS.parseHex(found.group(1)), StandardCharsets.UTF_8));
    }

    /**
     * Takes the carried label out of the roles of an admonition, leaving the roles the author gave.
     *
     * @param roles the space-separated roles of the admonition's DocBook element
     * @return the remaining roles, separated by single spaces
     */
    static String without(String roles) {
        return CARRIED.matcher(roles).replaceAll("").strip().replaceAll("\\s+", " ");
    }

    private static void labelled(StructuralNode node) {
        if (ADMONITION.equals(node.getContext())) {
            String label = Optional.ofNullable(node.getAttribute("textlabel")).map(Object::toString).orElse("");
            node.addRole(ROLE + DIGITS.formatHex(label.getBytes(StandardCharsets.UTF_8)));
        }
        node.getBlocks().forEach(AdmonitionLabels::labelled);
        nested(node).forEach(AdmonitionLabels::labelled);
    }

    private static Stream<StructuralNode> nested(StructuralNode node) {
        if (node instanceof Table table) {
            return Stream.of(table.getHeader(), table.getBody(), table.getFooter()).flatMap(List::stream)
                .flatMap(row -> row.getCells().stream())
                .flatMap(cell -> Optional.ofNullable(cell.getInnerDocument()).stream());
        }
        return node instanceof DescriptionList list ? list.getItems().stream()
            .flatMap(entry -> Optional.ofNullable(entry.getDescription()).stream()) : Stream.empty();
    }
}
