package eu.ciechanowiec.adocent.document.tree;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceContext;
import eu.ciechanowiec.adocent.document.line.SourceContexts;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.parse.DocumentStructure;
import eu.ciechanowiec.adocent.facts.parse.MarkupCell;
import eu.ciechanowiec.adocent.facts.parse.ReferenceContext;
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
@SuppressFBWarnings(
    justification = "The root is the live node of the parsed document, which readers walk in place and none can copy",
    value = "EI_EXPOSE_REP"
)
public record NativeStructure(StructuralNode root, ProseContext context, Set<Integer> metadata) {

    private static final Set<String> BODIES = Set.of("document", "preamble", "section");

    private static final Set<String> LISTS = Set.of("olist", "ulist");

    public NativeStructure {
        metadata = Set.copyOf(metadata);
    }

    /**
     * Retains direct prose bodies, native siblings and table header coverage facts.
     *
     * @return immutable facts for the normal structural checks
     */
    public DocumentStructure read() {
        List<Located> nodes = this.walk(new Located(this.root(), this.context(), Optional.empty(), Optional.empty()))
            .toList();
        List<SourceContext> lines = new SourceContexts(this.context().spans().source()).lines();
        return new DocumentStructure(
            nodes.stream().filter(located -> located.cell().isEmpty() && BODIES.contains(located.node().getContext()))
                .map(located -> new NativeBody(located.node(), located.context(), this.metadata()).read()).toList(),
            nodes.stream().filter(located -> LISTS.contains(located.node().getContext()))
                .map(
                    located -> new NativeList(located.node(), located.context(), this.metadata()).group(
                        located.previous().flatMap(
                            node -> new NativeBody(node, located.context(), this.metadata()).paragraph()
                        ),
                        located.previous().isEmpty()
                    )
                ).filter(group -> !group.items().isEmpty()).toList(),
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
                    located -> new ReferenceProse(located.node(), located.context()).visuals(located.cell(), lines)
                ).toList(),
                List.of()
            ),
            nodes.stream().flatMap(
                located -> new NativeBlockAnchor(located.node(), located.context(), lines).attached().stream()
            ).toList(),
            new NativeDescriptionTerms(this.root(), this.context()).all()
        );
    }

    private Stream<Located> walk(Located located) {
        if (new NativeBody(located.node(), located.context(), this.metadata()).quoted()) {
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
        ).flatMap(this::walk);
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
        return NodeSpan.reportedLine(node) + Math.toIntExact(Math.max(1, lines)) - 1;
    }

    private record Located(
        StructuralNode node, ProseContext context, Optional<LocatedCell> cell, Optional<StructuralNode> previous
    ) {
    }
}
