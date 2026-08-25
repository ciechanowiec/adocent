package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.ListItem;
import eu.ciechanowiec.adocent.api.Paragraph;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.ast.StructuralNode;

/**
 * The gathering of the list items of a document.
 *
 * <p>An item names its siblings and carries its continuations, and the paragraph written on its own
 * line names the item back. The item it names is a stripped copy that carries neither siblings nor
 * continuations, which is what keeps a walk of the model from walking in a circle.
 *
 * @param context what every piece of body prose is built with
 */
record ListItems(ProseContext context) {

    /**
     * Gathers every list item among the given nodes.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return the list items, in the order they are written
     */
    List<ListItem> from(Collection<StructuralNode> nodes) {
        return nodes.stream().flatMap(node -> NodeTree.asItem(node).stream()).map(this::item).toList();
    }

    /**
     * Strips one parsed item down to what a paragraph inside it may name.
     *
     * @param raw the parsed item
     * @return the item without its own header, siblings or continuations
     */
    ListItem bare(ParsedItem raw) {
        return new ListItem(
            raw.marker(),
            NodeTree.depthOf(raw.node()),
            Optional.empty(),
            List.of(),
            List.of(),
            this.fragment(raw).span()
        );
    }

    private ListItem item(ParsedItem raw) {
        List<Paragraph> continuations = new Paragraphs(this.context()).from(raw.node().getBlocks());
        return new ListItem(
            raw.marker(),
            NodeTree.depthOf(raw.node()),
            this.header(raw, continuations),
            this.siblings(raw),
            continuations,
            this.fragment(raw).span()
        );
    }

    private Optional<Paragraph> header(ParsedItem raw, List<Paragraph> continuations) {
        return Stream.of(raw)
            .filter(ParsedItem::wording)
            .map(
                item -> this.context().paragraph(
                    this.fragment(item), Optional.of(this.bare(item)), Optional.empty(), continuations
                )
            )
            .findFirst();
    }

    private List<ListItem> siblings(ParsedItem raw) {
        int written = NodeSpan.reportedLine(raw.node());
        return NodeTree.itemsOf(raw.node().getParent())
            .filter(other -> NodeSpan.reportedLine(other.node()) != written)
            .map(this::bare)
            .toList();
    }

    private SourceFragment fragment(ParsedItem raw) {
        List<String> written = List.of(raw.source().split("\n", -1));
        return this.context().spans().fragment(NodeSpan.reportedLine(raw.node()), written, 1);
    }
}
