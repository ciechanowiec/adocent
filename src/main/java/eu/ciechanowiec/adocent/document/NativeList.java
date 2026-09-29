package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListIntroduction;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.asciidoctor.ast.StructuralNode;

/**
 * Native list siblings and their introduction within one source context.
 *
 * @param node     the native list node
 * @param context  the outer or independent cell source context
 * @param metadata native source-record positions excluded from list obligations
 */
record NativeList(StructuralNode node, ProseContext context, Set<Integer> metadata) {

    NativeList {
        metadata = Set.copyOf(metadata);
    }

    /**
     * Retains the list's native ownership and the placement of its introduction.
     *
     * @param previous   the immediately preceding native prose paragraph
     * @param firstBlock whether this list is its parent's first block
     * @return the immutable sibling group
     */
    ListGroup group(Optional<Paragraph> previous, boolean firstBlock) {
        List<ListMember> items = NodeTree.itemsOf(this.node())
            .filter(raw -> !this.metadata().contains(NodeSpan.reportedLine(raw.node())))
            .map(this::member).toList();
        Optional<ParsedItem> parent = NodeTree.asItem(this.node().getParent());
        Optional<Paragraph> introduction = previous.or(
            () -> parent.flatMap(raw -> new ListItems(this.context()).item(raw).header())
        );
        boolean firstChild = parent.isPresent() && firstBlock;
        return new ListGroup(
            items, new ListIntroduction(
                introduction, parent.isPresent() && previous.isPresent(), previous.isPresent() || firstChild
            ),
            NodeTree.depthOf(this.node()) + 1, "olist".equals(this.node().getContext()),
            NodeSpan.reportedLine(this.node()), parent.map(this::member)
        );
    }

    private ListMember member(ParsedItem raw) {
        return new ListMember(
            new ListItems(this.context()).item(raw), NodeSpan.reportedLine(raw.node()), !raw.node().getBlocks()
                .isEmpty(),
            raw.node().getBlocks().stream().map(StructuralNode::getContext).toList()
        );
    }
}
