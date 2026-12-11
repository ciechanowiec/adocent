package eu.ciechanowiec.adocent.document.tree;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.TableCell;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.ast.StructuralNode;

/**
 * Everything of a document that is read from the parsed tree.
 *
 * <p>The tree is flattened once and every part of the model is then gathered out of that one flat
 * run of nodes. Gathering the prose node by node rather than kind by kind is what keeps the
 * paragraphs in the order the document writes them, whether a paragraph stands on its own, is written
 * on the line of a list item, or is the text of a table cell.
 *
 * @param context what every piece of body prose is built with
 * @param root    the root of the parsed tree
 * @param anchors the anchors declared anywhere in the document
 */
@SuppressFBWarnings(
    justification = "The root is the live node of the parsed document, which readers walk in place and none can copy",
    value = "EI_EXPOSE_REP"
)
public record MarkupTree(ProseContext context, StructuralNode root, List<Anchor> anchors) {

    /**
     * Copies the anchors so that the model stays the model it was built from.
     */
    public MarkupTree {
        anchors = List.copyOf(anchors);
    }

    @Override
    public List<Anchor> anchors() {
        return List.copyOf(this.anchors);
    }

    /**
     * Gives the top-level sections, each carrying its own subsections.
     *
     * @return the sections, in the order they are written
     */
    public List<Section> sections() {
        return new Sections(this.context(), this.anchors()).under(this.root());
    }

    /**
     * Gives every paragraph of body prose, wherever it is written.
     *
     * @return the paragraphs, in the order they are written
     */
    public List<Paragraph> paragraphs() {
        List<Paragraph> found = new ArrayList<>();
        this.nodes().forEach(node -> found.addAll(this.at(node)));
        return List.copyOf(found);
    }

    /**
     * Gives every list item, each naming its siblings and carrying its continuations.
     *
     * @return the list items, in the order they are written
     */
    public List<ListItem> listItems() {
        List<StructuralNode> nodes = this.nodes();
        Map<StructuralNode, ListItem> items = new ListItems(this.context()).byNode(nodes);
        return nodes.stream().flatMap(
            node -> Stream.concat(
                Optional.ofNullable(items.get(node)).stream(),
                new TableCells(this.context()).items(List.of(node)).stream()
            )
        ).toList();
    }

    /**
     * Gives every listing and literal block, each with its native origin.
     *
     * @return the blocks, in the order they are written
     */
    public List<ReadBlock> blocks() {
        return new Blocks(this.context().spans()).from(new NodeTree(this.root()).withCells());
    }

    /**
     * Gives every table cell.
     *
     * <p>A cell written as AsciiDoc holds blocks of its own, and each of them names the cell it was
     * written in, so the cells are read from the paragraphs and each of them is given once.
     *
     * @param paragraphs the paragraphs the tree was read into
     * @return the cells, in the order they are written
     */
    public List<TableCell> cells(Collection<Paragraph> paragraphs) {
        return paragraphs.stream()
            .flatMap(paragraph -> paragraph.cell().stream())
            .distinct()
            .toList();
    }

    private List<StructuralNode> nodes() {
        return new NodeTree(this.root()).all();
    }

    private List<Paragraph> at(StructuralNode node) {
        List<StructuralNode> only = List.of(node);
        return Stream.of(
            new Paragraphs(this.context()).from(only),
            new TableCells(this.context()).from(only),
            new ListItems(this.context()).headers(only)
        ).flatMap(List::stream).toList();
    }
}
