package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.TableCell;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.asciidoctor.ast.Cell;
import org.asciidoctor.ast.Row;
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

    private static Stream<Table> tables(StructuralNode node) {
        return node instanceof Table table ? Stream.of(table) : Stream.empty();
    }

    private List<Paragraph> inTable(Table table) {
        List<Row> rows = new ArrayList<>(table.getHeader());
        int headers = rows.size();
        rows.addAll(table.getBody());
        rows.addAll(table.getFooter());
        Collection<Paragraph> found = new ArrayList<>();
        for (int index = 0; index < rows.size(); index += 1) {
            found.addAll(this.inRow(rows.get(index), index + 1, index < headers));
        }
        return List.copyOf(found);
    }

    private List<Paragraph> inRow(Row row, int number, boolean header) {
        Collection<Paragraph> found = new ArrayList<>();
        int column = 1;
        int reportedLine = -1;
        for (Cell cell : row.getCells()) {
            List<String> written = written(cell);
            int reported = NodeSpan.reportedLine(cell);
            int fromColumn = reported == reportedLine ? column : 1;
            SourceFragment fragment = this.context().spans().fragment(
                reported, written, fromColumn
            );
            found.addAll(this.prose(cell, fragment, number, header));
            column = fragment.firstColumn() + written.getFirst().strip().length();
            reportedLine = reported;
        }
        return List.copyOf(found);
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

    private List<Paragraph> prose(Cell cell, SourceFragment fragment, int number, boolean header) {
        TableCell placed = new TableCell(
            this.context().attributes().filled(fragment.raw()),
            number,
            cell.getColumn().getColumnNumber(),
            header,
            fragment.span()
        );
        return Optional.ofNullable(cell.getInnerDocument())
            .map(inner -> this.blocks(inner, placed))
            .orElseGet(
                () -> List.of(
                    this.context().paragraph(fragment, Optional.empty(), Optional.of(placed), List.of())
                )
            );
    }

    /*
     * The nested document is walked the way the outer one is, node by node, so the paragraphs come
     * back in the order the cell writes them rather than in the order the kinds of them were asked
     * for. The cell each of them was written in is filled in afterwards, because the builders of a
     * paragraph read a node and know nothing of the table around it.
     */
    private List<Paragraph> blocks(StructuralNode inner, TableCell placed) {
        Paragraphs paragraphs = new Paragraphs(this.context());
        ListItems items = new ListItems(this.context());
        Collection<Paragraph> found = new ArrayList<>();
        for (StructuralNode node : new NodeTree(inner).all()) {
            List<StructuralNode> only = List.of(node);
            Stream.concat(
                paragraphs.from(only).stream(),
                items.from(only).stream().flatMap(item -> item.header().stream())
            ).map(paragraph -> within(paragraph, placed)).forEach(found::add);
        }
        return List.copyOf(found);
    }

    private static Paragraph within(Paragraph paragraph, TableCell placed) {
        return new Paragraph(
            paragraph.text(),
            paragraph.sentences(),
            paragraph.listItem(),
            Optional.of(placed),
            paragraph.continuations(),
            paragraph.span()
        );
    }
}
