package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.StructuralNode;

/**
 * The gathering of the list items of a document.
 *
 * <p>An item names its siblings and carries its continuations, and the paragraph written on its own
 * line names the item back. The item it names is a stripped copy that carries neither siblings nor
 * continuations, which is what keeps a walk of the model from walking in a circle.
 *
 * <p>Every item of one list names the same siblings, so the items of a list are stripped once for
 * all of them rather than once for each item, and a reader that wants only the prose on the line
 * of an item builds no siblings at all.
 *
 * @param context what every piece of body prose is built with
 */
record ListItems(ProseContext context) {

    /*
     * What may stand between a marker and the wording of its item: blanks, and a checkbox with the
     * blanks after it.
     */
    private static final Pattern AFTER_MARKER = Pattern.compile("\\s*(?:\\[[ xX*]]\\s*)?");

    /**
     * Gathers every list item among the given nodes.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return the list items, in the order they are written
     */
    List<ListItem> from(Collection<StructuralNode> nodes) {
        Map<StructuralNode, ListItem> built = this.byNode(nodes);
        return nodes.stream().flatMap(node -> Optional.ofNullable(built.get(node)).stream()).toList();
    }

    /**
     * Gathers every list item among the given nodes, each under the node it was read from.
     *
     * @param nodes the nodes of the parsed tree
     * @return the list items, each under its own node
     */
    Map<StructuralNode, ListItem> byNode(Collection<StructuralNode> nodes) {
        List<ParsedItem> items = nodes.stream().flatMap(node -> NodeTree.asItem(node).stream()).toList();
        Map<ContentNode, Family> families = items.stream().map(raw -> raw.node().getParent()).distinct()
            .collect(Collectors.toMap(Function.identity(), this::family));
        return items.stream().collect(
            Collectors.toMap(ParsedItem::node, raw -> this.item(raw, this.familyOf(raw, families)), (first, _) -> first)
        );
    }

    /**
     * Gathers the prose written on the line of every list item among the given nodes.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return the paragraphs, in the order they are written
     */
    List<Paragraph> headers(Collection<StructuralNode> nodes) {
        return nodes.stream().flatMap(node -> NodeTree.asItem(node).stream())
            .flatMap(raw -> this.header(raw).stream()).toList();
    }

    /**
     * Gathers every item of one list.
     *
     * @param items the parsed items of the list, in the order they are written
     * @return the list items, in the same order
     */
    List<ListItem> of(Collection<ParsedItem> items) {
        return this.from(items.stream().map(ParsedItem::node).toList());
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
            this.itemSpan(raw)
        );
    }

    /**
     * Builds the prose written on the line of one item, which names the item back but not its siblings.
     *
     * @param raw the parsed item
     * @return the paragraph on the item's own line, when the item carries one
     */
    Optional<Paragraph> header(ParsedItem raw) {
        return this.header(raw, new Paragraphs(this.context()).from(raw.node().getBlocks()));
    }

    private Optional<Paragraph> header(ParsedItem raw, List<Paragraph> continuations) {
        return Stream.of(raw)
            .filter(ParsedItem::wording)
            .map(
                item -> this.context().paragraph(
                    this.fragment(item), Optional.of(this.bare(item)), Optional.empty(), continuations
                )
            ).findFirst();
    }

    private ListItem item(ParsedItem raw, Family family) {
        List<Paragraph> continuations = new Paragraphs(this.context()).from(raw.node().getBlocks());
        return new ListItem(
            raw.marker(),
            NodeTree.depthOf(raw.node()),
            this.header(raw, continuations),
            family.besides(NodeSpan.reportedLine(raw.node())),
            continuations,
            this.itemSpan(raw)
        );
    }

    private Family familyOf(ParsedItem raw, Map<ContentNode, Family> families) {
        ContentNode list = raw.node().getParent();
        return Optional.ofNullable(families.get(list)).orElseGet(() -> this.family(list));
    }

    private Family family(ContentNode list) {
        List<ParsedItem> members = NodeTree.itemsOf(list).toList();
        return new Family(
            members.stream().map(member -> NodeSpan.reportedLine(member.node())).toList(),
            members.stream().map(this::bare).toList()
        );
    }

    private SourceSpan itemSpan(ParsedItem raw) {
        SourceFragment fragment = this.fragment(raw);
        SourceSpan span = fragment.span();
        String prefix = this.context().spans().source().at(fragment.firstLine()).text()
            .substring(0, fragment.firstColumn() - 1);
        int column = markerAt(prefix, raw.marker()).map(start -> start + 1).orElse(span.startColumn());
        return new SourceSpan(span.path(), span.startLine(), column, span.endLine(), span.endColumn());
    }

    /*
     * The marker stands at the first place it is written before the wording that nothing follows
     * but what may stand between a marker and its wording. The items read are those of bulleted,
     * numbered and callout lists, whose items the parser always gives a marker.
     */
    private static Optional<Integer> markerAt(String prefix, String marker) {
        Matcher after = AFTER_MARKER.matcher(prefix);
        return IntStream.rangeClosed(0, prefix.length() - marker.length())
            .filter(start -> prefix.startsWith(marker, start))
            .filter(start -> after.region(start + marker.length(), prefix.length()).matches())
            .boxed().findFirst();
    }

    private SourceFragment fragment(ParsedItem raw) {
        List<String> written = List.of(raw.source().split("\n", -1));
        return this.context().spans().fragment(NodeSpan.reportedLine(raw.node()), written, 1);
    }

    /*
     * The items of one list, each stripped, beside the lines they are reported at.
     */
    private record Family(List<Integer> lines, List<ListItem> members) {

        Family {
            lines = List.copyOf(lines);
            members = List.copyOf(members);
        }

        List<ListItem> besides(int line) {
            return IntStream.range(0, this.members().size()).filter(index -> this.lines().get(index) != line)
                .mapToObj(this.members()::get).toList();
        }
    }
}
