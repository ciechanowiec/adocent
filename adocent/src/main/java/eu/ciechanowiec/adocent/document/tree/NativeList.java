package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListIntroduction;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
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
        List<ParsedItem> raws = NodeTree.itemsOf(this.node())
            .filter(raw -> !this.metadata().contains(NodeSpan.reportedLine(raw.node()))).toList();
        ListItems built = new ListItems(this.context());
        List<ListItem> read = built.of(raws);
        List<ListMember> items = IntStream.range(0, raws.size())
            .mapToObj(index -> member(raws.get(index), read.get(index))).toList();
        Optional<ParsedItem> parent = NodeTree.asItem(this.node().getParent());
        Optional<Paragraph> introduction = previous.or(() -> parent.flatMap(built::header));
        boolean firstChild = parent.isPresent() && firstBlock;
        return new ListGroup(
            items, new ListIntroduction(
                introduction, parent.isPresent() && previous.isPresent(), previous.isPresent() || firstChild
            ),
            NodeTree.depthOf(this.node()) + 1, "olist".equals(this.node().getContext()),
            NodeSpan.reportedLine(this.node()), parent.map(raw -> member(raw, built.of(List.of(raw)).getFirst()))
        );
    }

    private static ListMember member(ParsedItem raw, ListItem item) {
        return new ListMember(
            item, NodeSpan.reportedLine(raw.node()), !raw.node().getBlocks().isEmpty(),
            raw.node().getBlocks().stream().map(StructuralNode::getContext).toList()
        );
    }
}
