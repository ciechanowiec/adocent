package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.StructuralNode;

/**
 * The gathering of the paragraphs of body prose of a document.
 *
 * <p>An admonition written inline is a paragraph as much as an ordinary one is, and so is the prose
 * of a quotation, so all of them are gathered here. What differs between them is only where the
 * wording starts on the line, which the finder of sources settles.
 *
 * @param context what every piece of body prose is built with
 */
record Paragraphs(ProseContext context) {

    private static final Set<String> PROSE = Set.of("paragraph", "admonition", "quote", "verse");

    /**
     * Gathers every paragraph among the given nodes.
     *
     * <p>The title of a block is body prose as much as the block itself is, so a node carrying one
     * yields the title before whatever prose the node holds, which is the order the two are written
     * in.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return the paragraphs, in the order they are written
     */
    List<Paragraph> from(Collection<StructuralNode> nodes) {
        return nodes.stream().flatMap(this::at).toList();
    }

    private Stream<Paragraph> at(StructuralNode node) {
        return Stream.concat(this.titled(node).stream(), this.prose(node));
    }

    private Optional<Paragraph> titled(StructuralNode node) {
        return Optional.ofNullable(node.getAttributes().get("adocent-title-source"))
            .filter(NativeTitle.class::isInstance).map(NativeTitle.class::cast).map(NativeTitle::text)
            .flatMap(written -> this.context().spans().titleOf(node, written))
            .map(this.context()::title);
    }

    /*
     * A delimited quote holds its prose in a paragraph of its own rather than in lines of its own,
     * so reading it as prose as well would place an empty paragraph over the whole of it.
     */
    private Stream<Paragraph> prose(StructuralNode node) {
        return Stream.of(node)
            .filter(written -> PROSE.contains(written.getContext()))
            .map(this::paragraph)
            .filter(paragraph -> !paragraph.text().isBlank());
    }

    private Paragraph paragraph(StructuralNode node) {
        SourceFragment fragment = this.context().spans().fragmentOf(node, NodeTree.linesOf(node));
        return "verse".equals(node.getContext()) ? this.context().verse(fragment, this.itemOf(node))
            : this.context().paragraph(fragment, this.itemOf(node), Optional.empty(), List.of());
    }

    private Optional<ListItem> itemOf(ContentNode node) {
        return NodeTree.asItem(node.getParent()).map(new ListItems(this.context())::bare);
    }
}
