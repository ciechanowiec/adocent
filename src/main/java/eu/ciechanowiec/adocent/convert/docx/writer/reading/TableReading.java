package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Cell;
import eu.ciechanowiec.adocent.convert.docx.writer.body.ColumnWidths;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Table;
import eu.ciechanowiec.adocent.convert.docx.writer.body.TableColumns;
import eu.ciechanowiec.adocent.convert.docx.writer.body.TableGrid;
import eu.ciechanowiec.adocent.convert.docx.writer.content.RowPlacement;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * The reading of one DocBook table.
 *
 * <p>A table is read from its title, which is its caption, and from its first group of columns, and
 * a table without a group of columns cannot be converted. The style of the table is the one its table
 * style names, and the table style otherwise. A group has one column for each column specification,
 * or, when it specifies none, one for each cell of its longest row. The rows of the first head of the
 * group are the header rows. The rows of its first body are the body rows, and the rows standing in
 * the group itself are when it has no body. The foot of a group is not read, so its rows are not
 * written. Any element a table, a group, a section or a row holds beyond these is one the writer
 * cannot convert.
 *
 * @param reading the reading of the document, which reads what the cells hold
 */
record TableReading(Reading reading) {

    private static final String TITLE = "title";

    private static final String GROUP = "tgroup";

    private static final String COLUMN = "colspec";

    private static final String HEAD = "thead";

    private static final String BODY = "tbody";

    private static final String ROW = "row";

    private static final String ENTRY = "entry";

    private static final Set<String> TABLE_PARTS = Set.of(TITLE, GROUP);

    private static final Set<String> GROUP_PARTS = Set.of(COLUMN, HEAD, BODY, "tfoot", ROW);

    private static final Set<String> SECTION_PARTS = Set.of(ROW);

    private static final Set<String> ROW_PARTS = Set.of(ENTRY);

    private static final String STYLE = "Table";

    /**
     * Reads one table.
     *
     * @param table the table or informal table
     * @return the table
     */
    Table table(Element table) {
        List<Element> parts = this.parts(table, TABLE_PARTS);
        Element group = named(parts, GROUP).findFirst().orElseThrow(
            () -> new FailedRunException(
                "The DOCX writer cannot convert a DocBook <%s> without a <tgroup>".formatted(table.getLocalName())
            )
        );
        Inlines caption = named(parts, TITLE).findFirst().map(title -> this.reading().inlines(title).trimmed())
            .orElseGet(Inlines::empty);
        String style = Nodes.attribute(table, "tabstyle").orElse(STYLE);
        return new Table(Nodes.identity(table), caption, style, this.grid(group, ColumnWidths.share(table)));
    }

    private TableGrid grid(Element group, double share) {
        List<Element> parts = this.parts(group, GROUP_PARTS);
        List<Element> specifications = named(parts, COLUMN).toList();
        CellReading cells = new CellReading(this.reading(), specifications);
        List<List<Cell>> head = named(parts, HEAD).findFirst().map(section -> this.rows(section, cells))
            .orElseGet(List::of);
        List<List<Cell>> body = named(parts, BODY).findFirst().map(section -> this.rows(section, cells))
            .orElseGet(() -> named(parts, ROW).map(row -> this.row(row, cells)).toList());
        int count = specifications.isEmpty()
            ? Stream.concat(head.stream(), body.stream()).mapToInt(List::size).max().orElse(0)
            : specifications.size();
        if (count == 0) {
            throw new FailedRunException("The DOCX writer cannot convert a DocBook <tgroup> without columns");
        }
        TableColumns columns = TableColumns.of(specifications, share, count);
        return new TableGrid(columns, RowPlacement.placed(head, count), RowPlacement.placed(body, count));
    }

    private List<List<Cell>> rows(Element section, CellReading cells) {
        return this.parts(section, SECTION_PARTS).stream().map(row -> this.row(row, cells)).toList();
    }

    private List<Cell> row(Element row, CellReading cells) {
        return this.parts(row, ROW_PARTS).stream().map(cells::cell).toList();
    }

    /*
     * The elements a part of a table holds, refusing any element it cannot hold and anything else
     * that may not stand between blocks.
     */
    private List<Element> parts(Element parent, Set<String> names) {
        for (Node node : Nodes.children(parent)) {
            this.part(node, parent, names);
        }
        return Nodes.elements(parent);
    }

    private void part(Node node, Element parent, Set<String> names) {
        if (node instanceof Element element) {
            admitted(element, parent, names);
        } else {
            this.reading().block(node, parent);
        }
    }

    /*
     * Refuses an element that the part of a table holding it cannot hold.
     */
    private static void admitted(Element element, Element parent, Set<String> names) {
        if (!names.contains(element.getLocalName())) {
            throw Reading.unsupported(element, parent);
        }
    }

    private static Stream<Element> named(List<Element> elements, String name) {
        return elements.stream().filter(element -> name.equals(element.getLocalName()));
    }
}
