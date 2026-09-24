package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.BlockOrigin;
import eu.ciechanowiec.adocent.api.VisualCaption;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.asciidoctor.ast.StructuralNode;

/**
 * Same-parent declaration, explanation and caption ownership for one native visual.
 *
 * @param node    the visual node
 * @param context its original source context
 */
record VisualContext(StructuralNode node, ProseContext context) {

    private static final Set<String> DRAWING_KINDS = Set.of("literal", "listing");

    boolean declaredFigure() {
        return this.previous().filter(VisualClauses::figure).isPresent();
    }

    boolean associatedProse() {
        return this.previous().filter(VisualClauses::explains).isPresent()
            || this.next().filter(VisualClauses::explains).isPresent();
    }

    boolean decorative() {
        return this.previous().filter(VisualClauses::decorative).isPresent();
    }

    VisualCaption caption() {
        return title(this.node()).map(value -> new VisualCaption(Optional.of(value), true))
            .orElseGet(this::enclosingCaption);
    }

    private VisualCaption enclosingCaption() {
        Optional<StructuralNode> example = this.parent().filter(parent -> "example".equals(parent.getContext()))
            .filter(parent -> title(parent).isPresent());
        if (example.isEmpty()) {
            return new VisualCaption(Optional.empty(), true);
        }
        StructuralNode parent = example.orElseThrow();
        return this.qualified(parent) ? new VisualCaption(title(parent), true)
            : new VisualCaption(Optional.empty(), !this.ambiguous(parent));
    }

    Optional<Block> diagram() {
        return drawing(this.node(), this.context());
    }

    private boolean qualified(StructuralNode parent) {
        List<StructuralNode> children = parent.getBlocks();
        return "example".equals(parent.getContext())
            && children.stream().filter(this::visual).count() == 1
            && children.stream().allMatch(child -> this.same(child) || VisualClauses.explains(child));
    }

    private boolean ambiguous(StructuralNode parent) {
        List<StructuralNode> children = parent.getBlocks();
        return children.stream().filter(this::visual).count() == 1
            && children.stream().allMatch(child -> this.same(child) || "paragraph".equals(child.getContext()));
    }

    private boolean visual(StructuralNode child) {
        return "image".equals(child.getContext()) || drawing(child, this.context()).isPresent();
    }

    private Optional<StructuralNode> previous() {
        return this.neighbor(-1);
    }

    private Optional<StructuralNode> next() {
        return this.neighbor(1);
    }

    private Optional<StructuralNode> neighbor(int direction) {
        List<StructuralNode> siblings = this.parent().map(StructuralNode::getBlocks).orElse(List.of());
        return IntStream.range(0, siblings.size()).filter(index -> this.same(siblings.get(index)))
            .map(index -> index + direction).filter(index -> index >= 0 && index < siblings.size())
            .mapToObj(siblings::get).findFirst();
    }

    private boolean same(StructuralNode other) {
        return this.node().getContext().equals(other.getContext())
            && SourceRecords.position(this.node()).equals(SourceRecords.position(other));
    }

    private Optional<StructuralNode> parent() {
        return Optional.ofNullable(this.node().getParent()).filter(StructuralNode.class::isInstance)
            .map(StructuralNode.class::cast);
    }

    private static Optional<String> title(StructuralNode node) {
        return Optional.ofNullable(node.getTitle()).filter(value -> !value.isBlank());
    }

    private static Optional<Block> drawing(StructuralNode node, ProseContext context) {
        if (!DRAWING_KINDS.contains(node.getContext())) {
            return Optional.empty();
        }
        return new Blocks(context.spans()).from(List.of(node)).stream()
            .filter(block -> block.origin().filter(BlockOrigin::diagram).isPresent()).findFirst();
    }
}
