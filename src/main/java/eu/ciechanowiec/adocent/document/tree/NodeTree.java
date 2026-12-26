package eu.ciechanowiec.adocent.document.tree;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.ListItem;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * The parsed tree read as one flat run of nodes in document order.
 *
 * <p>Flattening the tree once is what lets each part of the model be gathered by asking which nodes
 * are of a kind, rather than by every part of the model walking the tree again with a walk of its
 * own.
 *
 * <p>The parser names a {@link Block} and a {@link ListItem} of its own, and the model names both of
 * those too. This is therefore the one file that speaks the parser's names, and everything the rest
 * of the package needs of a node is asked for here instead, so that nowhere else has to say which of
 * the two meanings of a name it means.
 *
 * @param root the root of the parsed tree
 */
record NodeTree(StructuralNode root) {

    /*
     * The contexts the parser writes a list of items as. A description list is not among them,
     * because the parser keeps the entries of one apart from the items of these three.
     */
    private static final Set<String> LISTS = Set.of("ulist", "olist", "colist");

    /**
     * Gives every node of the tree, the root included, in document order.
     *
     * @return the nodes of the tree
     */
    List<StructuralNode> all() {
        return this.flattened(this.root()).toList();
    }

    /**
     * Gives the nodes of the document and of each native AsciiDoc table-cell document.
     *
     * @return the nodes, retaining each cell's actual independent parse
     */
    List<StructuralNode> withCells() {
        return this.all().stream().flatMap(NodeTree::withInner).toList();
    }

    private static Stream<StructuralNode> withInner(StructuralNode node) {
        Stream<StructuralNode> inner = Stream.of(node)
            .filter(Table.class::isInstance).map(Table.class::cast)
            .flatMap(table -> Stream.of(table.getHeader(), table.getBody(), table.getFooter()))
            .flatMap(List::stream)
            .flatMap(row -> row.getCells().stream())
            .flatMap(cell -> Optional.ofNullable(cell.getInnerDocument()).stream())
            .flatMap(document -> new NodeTree(document).withCells().stream());
        return Stream.concat(Stream.of(node), inner);
    }

    /**
     * Reads one node as an item of a list, when the node is one.
     *
     * @param node the node to read
     * @return what the parser holds about the item, or nothing when the node is not one
     */
    static Optional<ParsedItem> asItem(ContentNode node) {
        return Stream.of(node)
            .filter(ListItem.class::isInstance)
            .map(ListItem.class::cast)
            .map(NodeTree::read)
            .findFirst();
    }

    /**
     * Reads the items of a list, when the given node is one.
     *
     * @param node the node to read, which is the list an item is written in when it is one
     * @return what the parser holds about each item of the list, in the order they are written
     */
    static Stream<ParsedItem> itemsOf(ContentNode node) {
        return Stream.of(node)
            .filter(StructuralNode.class::isInstance)
            .map(StructuralNode.class::cast)
            .filter(NodeTree::isList)
            .flatMap(list -> list.getBlocks().stream())
            .flatMap(item -> asItem(item).stream());
    }

    /**
     * Gives the lines a node carries verbatim.
     *
     * @param node the node to read
     * @return the lines of the node, and nothing when the node carries no lines of its own
     */
    static List<String> linesOf(StructuralNode node) {
        return Stream.of(node)
            .filter(Block.class::isInstance)
            .map(Block.class::cast)
            .map(block -> List.copyOf(block.getLines()))
            .findFirst()
            .orElseGet(List::of);
    }

    /*
     * The parser reports the level of the section a list sits in rather than how deeply the list is
     * nested, so the nesting is counted from the lists the node is written inside.
     */
    static int depthOf(ContentNode node) {
        return Optional.ofNullable(node.getParent())
            .filter(parent -> isList(parent) || "list_item".equals(parent.getContext()))
            .map(parent -> depthOf(parent) + Math.toIntExact(Stream.of(parent).filter(NodeTree::isList).count()))
            .orElse(0);
    }

    private Stream<StructuralNode> flattened(StructuralNode node) {
        return Stream.concat(Stream.of(node), node.getBlocks().stream().flatMap(this::flattened));
    }

    private static boolean isList(ContentNode node) {
        return LISTS.contains(node.getContext());
    }

    private static ParsedItem read(ListItem item) {
        return new ParsedItem(
            item,
            Optional.ofNullable(item.getMarker()).orElse(""),
            Optional.ofNullable(item.getSource()).orElse(""),
            item.hasText()
        );
    }
}
