package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.BlockKind;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.StructuralNode;

/**
 * The gathering of the verbatim blocks of a document.
 *
 * <p>A verbatim block is placed by its content rather than by its delimiter, because the parser
 * reports a delimited block at the line the delimiter stands on while a finding about the block has
 * to point at the content inside it.
 *
 * @param spans the finder of the sources a node was written in
 */
record Blocks(NodeSpan spans) {

    private static final Map<String, BlockKind> KINDS = Map.of(
        "listing", BlockKind.LISTING, "literal", BlockKind.LITERAL
    );

    /**
     * Gathers every verbatim block among the given nodes.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return the verbatim blocks, in the order they are written
     */
    List<Block> from(Collection<StructuralNode> nodes) {
        return nodes.stream()
            .flatMap(node -> kind(node).map(kind -> this.block(node, kind)).stream())
            .toList();
    }

    private static Optional<BlockKind> kind(ContentNode node) {
        return Optional.ofNullable(KINDS.get(node.getContext()));
    }

    private Block block(StructuralNode node, BlockKind kind) {
        List<String> lines = NodeTree.linesOf(node);
        return new Block(
            kind,
            Optional.ofNullable(node.getAttribute("language")).map(String::valueOf),
            lines,
            this.spans().fragmentOf(node, lines).span()
        );
    }
}
