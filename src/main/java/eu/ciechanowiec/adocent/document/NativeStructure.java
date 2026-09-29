package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.DocumentStructure;
import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.MarkupCell;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ProseBody;
import eu.ciechanowiec.adocent.facts.ReferenceContext;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * Structural ownership from the existing native parse, with independent cell source contexts.
 *
 * @param root     the parsed outer document
 * @param context  shared source and language data
 * @param metadata native source-record positions excluded from ordinary prose/list obligations
 */
record NativeStructure(StructuralNode root, ProseContext context, Set<Integer> metadata) {

    private static final Set<String> BODIES = Set.of("document", "preamble", "section");

    private static final Set<String> PROSE = Set.of("paragraph", "admonition");

    private static final Set<String> LISTS = Set.of("olist", "ulist");

    NativeStructure {
        metadata = Set.copyOf(metadata);
    }

    /**
     * Retains direct prose bodies, native siblings and table header coverage facts.
     *
     * @return immutable facts for the normal structural checks
     */
    DocumentStructure read() {
        List<Located> nodes = this.walk(new Located(this.root(), this.context(), Optional.empty(), Optional.empty()))
            .toList();
        return new DocumentStructure(
            nodes.stream().filter(located -> located.cell().isEmpty() && BODIES.contains(located.node().getContext()))
                .map(this::body).toList(),
            nodes.stream().filter(located -> LISTS.contains(located.node().getContext())).map(this::list)
                .filter(group -> !group.items().isEmpty()).toList(),
            nodes.stream().filter(located -> located.node() instanceof Table)
                .map(located -> new NativeTable((Table) located.node(), located.context().spans()).grid()).toList(),
            nodes.stream().flatMap(located -> located.cell().stream()).distinct().map(this::cell).toList(),
            new ReferenceContext(
                nodes.stream().flatMap(located -> new ReferenceProse(located.node(), located.context()).paragraphs())
                    .toList(), List.of(),
                nodes.stream().flatMap(
                    located -> new ReferenceProse(located.node(), located.context()).scopes(located.cell())
                ).toList(),
                nodes.stream().flatMap(
                    located -> new ReferenceProse(located.node(), located.context()).visuals(located.cell())
                ).toList(),
                List.of()
            ),
            nodes.stream().flatMap(
                located -> new NativeBlockAnchor(located.node(), located.context()).attached().stream()
            ).toList()
        );
    }

    private Stream<Located> walk(Located located) {
        if (quoted(located.node())) {
            return Stream.empty();
        }
        return Stream.concat(Stream.of(located), Stream.concat(this.children(located), this.cells(located)));
    }

    private Stream<Located> children(Located parent) {
        List<StructuralNode> children = parent.node().getBlocks();
        return IntStream.range(0, children.size()).mapToObj(
            index -> new Located(
                children.get(index), parent.context(),
                parent.cell(), index == 0 ? Optional.empty() : Optional.of(children.get(index - 1))
            )
        )
            .flatMap(this::walk);
    }

    private Stream<Located> cells(Located located) {
        if (!(located.node() instanceof Table table)) {
            return Stream.empty();
        }
        TableCells cells = new TableCells(located.context());
        return cells.located(table).stream().flatMap(
            cell -> Optional.ofNullable(cell.node().getInnerDocument())
                .stream().flatMap(
                    inner -> this.walk(new Located(inner, cells.inside(cell), Optional.of(cell), Optional.empty()))
                )
        );
    }

    private ProseBody body(Located located) {
        List<BodyParagraph> paragraphs = located.node().getBlocks().stream().filter(node -> !quoted(node))
            .flatMap(node -> this.direct(node, located.context())).toList();
        return new ProseBody(paragraphs);
    }

    private Stream<BodyParagraph> direct(StructuralNode node, ProseContext context) {
        if (PROSE.contains(node.getContext())) {
            SourceFragment fragment = ReferenceProse.extent(
                context.spans().fragmentOf(node, NodeTree.linesOf(node)), NodeTree.linesOf(node)
            );
            return this.paragraph(node, context).stream().map(
                paragraph -> ReferenceProse.occurrence(paragraph, fragment)
            );
        }
        return Stream.of(node).filter(child -> "olist".equals(child.getContext()))
            .flatMap(NodeTree::itemsOf).filter(item -> !this.metadata().contains(NodeSpan.reportedLine(item.node())))
            .flatMap(
                raw -> new ListItems(context).item(raw).header().stream()
                    .map(
                        paragraph -> ReferenceProse.occurrence(
                            paragraph, ReferenceProse.extent(
                                context.spans().fragmentOf(raw.node(), raw.source().lines().toList()),
                                raw.source().lines().toList()
                            )
                        )
                    )
            );
    }

    private static ListMember member(ParsedItem raw, Located located) {
        return new ListMember(
            new ListItems(located.context()).item(raw), NodeSpan.reportedLine(raw.node()), !raw.node().getBlocks()
                .isEmpty(),
            raw.node().getBlocks().stream().map(StructuralNode::getContext).toList()
        );
    }

    private ListGroup list(Located located) {
        List<ListMember> items = NodeTree.itemsOf(located.node())
            .filter(raw -> !this.metadata().contains(NodeSpan.reportedLine(raw.node())))
            .map(raw -> member(raw, located))
            .toList();
        Optional<Paragraph> previous = located.previous().flatMap(node -> this.paragraph(node, located.context()));
        Optional<ParsedItem> parent = NodeTree.asItem(located.node().getParent());
        Optional<Paragraph> introduction = previous.or(
            () -> parent.flatMap(raw -> new ListItems(located.context()).item(raw).header())
        );
        return new ListGroup(
            items, introduction, NodeTree.depthOf(located.node()) + 1,
            "olist".equals(located.node().getContext()), NodeSpan.reportedLine(located.node()),
            parent.map(raw -> member(raw, located)),
            parent.isPresent() && previous.isPresent()
        );
    }

    private Optional<Paragraph> paragraph(StructuralNode node, ProseContext context) {
        return Stream.of(node).filter(child -> PROSE.contains(child.getContext()))
            .filter(child -> !this.metadata().contains(NodeSpan.reportedLine(child)))
            .map(child -> context.paragraph(context.spans().fragmentOf(child, NodeTree.linesOf(child))))
            .filter(paragraph -> !paragraph.text().isBlank()).findFirst();
    }

    private MarkupCell cell(LocatedCell cell) {
        int first = cell.fragment().firstLine();
        int reportedEnd = first + cell.fragment().lineCount() - 1;
        int last = Optional.ofNullable(cell.node().getInnerDocument())
            .stream().flatMap(inner -> new NodeTree(inner).withCells().stream())
            .mapToInt(NativeStructure::end).max().orElse(reportedEnd);
        int ending = Math.clamp(last, reportedEnd, this.context().spans().source().count());
        return new MarkupCell(cell.model(), first, ending, this.endColumn(cell, ending));
    }

    private int endColumn(LocatedCell cell, int last) {
        String text = String.valueOf(cell.node().getSource()).stripTrailing().lines()
            .reduce((_, line) -> line).orElse("").strip();
        String written = this.context().spans().source().at(last).text();
        int beginning = last == cell.fragment().firstLine() ? cell.fragment().firstColumn() - 1 : 0;
        int at = written.indexOf(text, beginning);
        return at < 0 ? written.length() : at + text.length();
    }

    private static int end(StructuralNode node) {
        long lines = NodeTree.asItem(node).map(item -> item.source().lines().count())
            .orElse((long) NodeTree.linesOf(node).size());
        return NodeSpan.reportedLine(node) + (int) Math.max(1, lines) - 1;
    }

    private static boolean quoted(StructuralNode node) {
        return Set.of("quote", "verse").contains(node.getContext())
            || Optional.ofNullable(node.getStyle()).filter(style -> Set.of("quote", "verse").contains(style))
                .isPresent();
    }

    private record Located(
        StructuralNode node, ProseContext context, Optional<LocatedCell> cell, Optional<StructuralNode> previous
    ) {
    }
}
