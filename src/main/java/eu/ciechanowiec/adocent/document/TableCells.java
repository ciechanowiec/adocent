package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.ListItem;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.Placement;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.TableCell;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.ast.Cell;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * The gathering of the text written in the table cells of a document.
 *
 * <p>The text of a cell is body prose, so each cell yields a paragraph that names the cell it was
 * written in. The parser reports every cell of a row at the same line, so the cells of a row are
 * placed by looking for each of them after the one before it, which is what tells two cells of a row
 * carrying the same text apart.
 *
 * <p>A cell written as AsciiDoc holds blocks of its own rather than one stretch of text, and the
 * parser hands those blocks back as a document nested in the cell, reporting each of them at the
 * line of the outer sources it was written on. Such a cell yields one paragraph per block instead of
 * one for the whole cell, because reading a cell holding a list as a single paragraph makes one
 * sentence of every item in it: a rule measuring a sentence then measures the list, and a rule
 * placing a finding inside it can place it no nearer than the first line of the whole. Every
 * paragraph read this way still names the cell it was written in, so what the cell is stays what it
 * was and only what counts as one piece of prose inside it changes.
 *
 * @param context what every piece of body prose is built with
 */
record TableCells(ProseContext context) {

    /**
     * Gathers the text of every table cell among the given nodes.
     *
     * @param nodes the nodes of the parsed tree, in document order
     * @return one paragraph per cell, in the order the cells are written
     */
    List<Paragraph> from(Collection<StructuralNode> nodes) {
        List<Paragraph> found = new ArrayList<>();
        nodes.stream().flatMap(TableCells::tables).forEach(table -> found.addAll(this.inTable(table)));
        return List.copyOf(found);
    }

    /**
     * Gathers native items from every AsciiDoc cell with that cell's source context.
     *
     * @param nodes the containing document nodes
     * @return the cell items, including their nested cell documents
     */
    List<ListItem> items(Collection<StructuralNode> nodes) {
        return nodes.stream().flatMap(TableCells::tables).flatMap(table -> this.located(table).stream())
            .flatMap(
                cell -> Optional.ofNullable(cell.node().getInnerDocument()).stream()
                    .flatMap(inner -> this.items(cell, inner).stream())
            ).toList();
    }

    private List<ListItem> items(LocatedCell cell, StructuralNode inner) {
        ProseContext cellContext = this.inside(cell);
        List<StructuralNode> nodes = new NodeTree(inner).all();
        return Stream.concat(
            new ListItems(cellContext).from(nodes).stream().map(item -> itemWithin(item, cell.model())),
            new TableCells(cellContext).items(nodes).stream()
        ).toList();
    }

    private static ListItem itemWithin(ListItem item, TableCell cell) {
        return new ListItem(
            item.marker(), item.depth(), item.header().map(paragraph -> within(paragraph, cell)),
            item.siblings(), item.continuations().stream().map(paragraph -> within(paragraph, cell)).toList(), item
                .span()
        );
    }

    private static Stream<Table> tables(StructuralNode node) {
        return node instanceof Table table ? Stream.of(table) : Stream.empty();
    }

    private List<Paragraph> inTable(Table table) {
        return this.located(table).stream().flatMap(cell -> this.prose(cell).stream()).toList();
    }

    /**
     * Retains each native cell's source context and actual physical column.
     *
     * @param table the already parsed table
     * @return cells in native row order
     */
    List<LocatedCell> located(Table table) {
        List<LocatedCell> found = new ArrayList<>();
        int column = 1;
        int reportedLine = -1;
        for (GridCell placed : new TableLayout(table).cells()) {
            Cell cell = placed.node();
            List<String> written = written(cell);
            int reported = NodeSpan.reportedLine(cell);
            SourceFragment fragment = this.context().spans().fragment(
                reported, written, reported == reportedLine ? column : 1
            );
            found.add(this.located(placed, fragment));
            column = fragment.firstColumn() + written.getFirst().strip().length();
            reportedLine = reported;
        }
        return List.copyOf(found);
    }

    private LocatedCell located(GridCell placed, SourceFragment fragment) {
        TableCell model = new TableCell(
            this.context().attributes().filled(fragment.raw()), placed.row(),
            placed.column(), placed.header(), fragment.span()
        );
        return new LocatedCell(placed.node(), fragment, model);
    }

    /*
     * A cell is placed by looking for it in the sources, so what is looked for is the cell as the
     * author wrote it rather than the text the cell carries. The text has been converted, and a
     * converted cross reference is a whole HTML anchor where the author wrote a macro. Looking for
     * the converted text finds nothing, so the cell falls back to the column the search began at,
     * and taking the length of the converted text for the length of the source then closes the cell
     * at a column the author never wrote at. Every later cell of the row is looked for after that
     * column, so one converted cell moves all the cells behind it.
     */
    private static List<String> written(Cell cell) {
        List<String> lines = String.valueOf(cell.getSource()).lines().toList();
        return lines.isEmpty() ? List.of("") : lines;
    }

    private List<Paragraph> prose(LocatedCell cell) {
        return Optional.ofNullable(cell.node().getInnerDocument())
            .map(inner -> this.blocks(inner, cell.model(), this.inside(cell)))
            .orElseGet(
                () -> List.of(
                    this.context().paragraph(
                        cell.fragment(), Optional.empty(),
                        Optional.of(cell.model()), List.of()
                    )
                )
            );
    }

    /**
     * Supplies the cell's own source-column boundary to its native descendants.
     *
     * @param cell the cell whose descendants are read
     * @return the scoped prose context
     */
    ProseContext inside(LocatedCell cell) {
        return new ProseContext(
            this.context().spans().within(cell.fragment()), this.context().attributes(),
            this.context().language(), this.context().wording()
        );
    }

    /*
     * The nested document is walked the way the outer one is, node by node, so the paragraphs come
     * back in the order the cell writes them rather than in the order the kinds of them were asked
     * for. The cell each of them was written in is filled in afterwards, because the builders of a
     * paragraph read a node and know nothing of the table around it.
     */
    private List<Paragraph> blocks(StructuralNode inner, TableCell placed, ProseContext context) {
        Paragraphs paragraphs = new Paragraphs(context);
        ListItems items = new ListItems(context);
        TableCells cells = new TableCells(context);
        Collection<Paragraph> found = new ArrayList<>();
        for (StructuralNode node : new NodeTree(inner).all()) {
            List<StructuralNode> only = List.of(node);
            Stream.of(
                paragraphs.from(only).stream(), items.from(only).stream().flatMap(item -> item.header().stream()),
                cells.from(only).stream()
            ).flatMap(stream -> stream).map(paragraph -> within(paragraph, placed)).forEach(found::add);
        }
        return List.copyOf(found);
    }

    private static Paragraph within(Paragraph paragraph, TableCell placed) {
        return paragraph.cell().isPresent() ? paragraph : new Paragraph(
            paragraph.text(),
            paragraph.sentences().stream().map(TableCells::within).toList(),
            paragraph.listItem(),
            Optional.of(placed),
            paragraph.continuations().stream().map(continuation -> within(continuation, placed)).toList(),
            paragraph.span()
        );
    }

    /*
     * A sentence the nested document placed in its body is placed in the cell the nested document
     * is written in. A sentence of a list item or of the bibliography keeps the nearer placement.
     */
    private static Sentence within(Sentence sentence) {
        return sentence.placement() == Placement.BODY
            ? new Sentence(sentence.text(), sentence.wording(), sentence.words(), Placement.TABLE_CELL, sentence.span())
            : sentence;
    }
}
