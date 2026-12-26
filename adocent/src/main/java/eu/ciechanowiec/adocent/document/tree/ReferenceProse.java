package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceContext;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.NativeVisual;
import eu.ciechanowiec.adocent.facts.parse.ReferenceScope;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * Native paragraph extents and sibling ownership used by reference checks.
 *
 * @param node    one node of the existing native parse
 * @param context its outer or independent cell source context
 */
record ReferenceProse(StructuralNode node, ProseContext context) {

    private static final Set<String> PROSE = Set.of("paragraph", "admonition");

    private static final Set<String> LISTS = Set.of("olist", "ulist");

    Stream<ReferenceScope> scopes(Optional<LocatedCell> cell) {
        Optional<StructuralNode> owner = owner(this.node())
            .or(() -> cell.flatMap(inside -> owner(inside.node())));
        return owner.stream().flatMap(
            list -> NodeTree.itemsOf(list).findFirst().stream()
                .map(first -> new ListItems(this.context()).bare(first).span().startColumn())
                .flatMap(column -> this.scopes(list, column))
        );
    }

    /*
     * The column of the first item of the list is the same for every paragraph the list owns, so it
     * is read once for all of them.
     */
    private Stream<ReferenceScope> scopes(StructuralNode list, int column) {
        return this.paragraphs().map(
            paragraph -> new ReferenceScope(
                paragraph.position(), paragraph.paragraph().span().startColumn(), NodeSpan.reportedLine(list), column
            )
        );
    }

    private static Optional<StructuralNode> owner(ContentNode node) {
        if (node instanceof StructuralNode structural && LISTS.contains(structural.getContext())) {
            return Optional.of(structural);
        }
        return Optional.ofNullable(node.getParent()).flatMap(ReferenceProse::owner);
    }

    /**
     * Gives the native visual occurrence of the node, which a node inside a table cell never has.
     *
     * @param cell  the table cell the node is written in, absent for a node outside every cell
     * @param lines what every line of the document is, swept once for the whole document
     * @return the visual the node establishes, or nothing
     */
    Stream<NativeVisual> visuals(Optional<LocatedCell> cell, List<SourceContext> lines) {
        return cell.isPresent() ? Stream.empty()
            : new NativeVisuals(this.node(), this.context(), lines).read().stream();
    }

    Stream<BodyParagraph> paragraphs() {
        StructuralNode current = this.node();
        if (PROSE.contains(current.getContext())) {
            SourceFragment fragment = extent(
                this.context().spans().fragmentOf(current, NodeTree.linesOf(current)), NodeTree.linesOf(current)
            );
            return Stream.of(occurrence(this.context().paragraph(fragment), fragment));
        }
        return LISTS.contains(current.getContext()) ? this.items() : this.cells();
    }

    private Stream<BodyParagraph> items() {
        return NodeTree.itemsOf(this.node()).flatMap(
            raw -> new ListItems(this.context()).header(raw).stream().map(
                paragraph -> occurrence(
                    paragraph, extent(
                        this.context().spans().fragmentOf(raw.node(), raw.source().lines().toList()),
                        raw.source().lines().toList()
                    )
                )
            )
        );
    }

    private Stream<BodyParagraph> cells() {
        return Stream.of(this.node()).filter(Table.class::isInstance).map(Table.class::cast)
            .flatMap(table -> new TableCells(this.context()).located(table).stream())
            .filter(cell -> Optional.ofNullable(cell.node().getInnerDocument()).isEmpty())
            .map(cell -> occurrence(this.context().paragraph(cell.fragment()), cell.fragment()));
    }

    /*
     * A last line the renderer wrote itself, such as the notice it leaves for an include it could not
     * open inside an AsciiDoc cell, is not on the written line, so the extent ends with that line.
     */
    static SourceFragment extent(SourceFragment fragment, List<String> lines) {
        String last = lines.isEmpty() ? "" : lines.getLast().strip();
        String written = fragment.source().at(fragment.firstLine() + fragment.lineCount() - 1).text();
        int from = fragment.lineCount() == 1 ? fragment.firstColumn() - 1 : 0;
        int at = written.indexOf(last, from);
        int end = at < 0 ? Math.min(fragment.lastColumn(), written.length()) : at + last.length();
        return new SourceFragment(
            fragment.source(), fragment.firstLine(), fragment.firstColumn(), fragment.lineCount(), end
        );
    }

    static BodyParagraph occurrence(Paragraph paragraph, SourceFragment fragment) {
        return new BodyParagraph(paragraph, fragment.firstLine(), fragment.lineCount(), fragment.lastColumn());
    }
}
