package eu.ciechanowiec.adocent.convert.docx;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.w3c.dom.Element;

/**
 * The columns of one table: how each aligns the cells that set no alignment, and how wide each is.
 *
 * <p>A column aligns its cells to the left, to the right or to the center when its specification
 * says so, and leaves them as they are otherwise. The widths are shares of the width of the text,
 * which is the same five and a half inches whatever the pages of the reference document measure. When
 * any width is known, the table is as wide as the shares together, in fiftieths of a percent rounded
 * half to even, it keeps the widths of its columns fixed, and each column is the whole twips its
 * share comes to. When none is, the table sizes itself and the text is divided evenly between the
 * columns.
 *
 * @param alignments the alignment of each column, or nothing for a column that sets none
 * @param widths     the share of the width of the text each column takes, zero when unknown
 */
record TableColumns(List<Optional<String>> alignments, List<Double> widths) {

    private static final Set<String> ALIGNMENTS = Set.of("left", "right", "center");

    private static final double TEXT = 7920;

    private static final double WHOLE = 5000;

    /**
     * Copies the columns so that the record holds what it was given and nothing reaches them after.
     */
    TableColumns {
        alignments = List.copyOf(alignments);
        widths = List.copyOf(widths);
    }

    /**
     * Reads the columns of a group from its column specifications.
     *
     * @param specifications the column specifications, none when the group specifies no column
     * @param share          the share of the width of the text the table takes, one for all of it
     * @param count          the number of columns
     * @return the columns
     */
    static TableColumns of(List<Element> specifications, double share, int count) {
        List<Optional<String>> alignments = specifications.isEmpty() ? Collections.nCopies(count, Optional.empty())
            : specifications.stream().map(TableColumns::alignment).toList();
        return new TableColumns(alignments, ColumnWidths.of(specifications, share, count));
    }

    /**
     * Reads the alignment a column specification or a cell sets.
     *
     * @param element the column specification or the cell
     * @return the alignment, or nothing when it sets none a word processor knows
     */
    static Optional<String> alignment(Element element) {
        return Nodes.attribute(element, "align").filter(ALIGNMENTS::contains);
    }

    /**
     * Writes the element by which a paragraph names its alignment.
     *
     * @param alignment the alignment
     * @return the element naming it
     */
    static String justified(String alignment) {
        return "<w:jc w:val=\"%s\" />".formatted(alignment);
    }

    /**
     * Gives the alignment of one column.
     *
     * @param column the index of the column, from zero
     * @return the alignment, or nothing when the column sets none
     */
    Optional<String> columnAlignment(int column) {
        return this.alignments().get(column);
    }

    /**
     * Writes the width of the table, then the indentation it is given, and its fixed layout when the
     * widths of its columns are known.
     *
     * @param indentation the elements of the table properties that indent the table, empty when it is
     *                    not indented
     * @return the elements of the table properties
     */
    String width(String indentation) {
        double total = this.widths().stream().reduce(0.0, Double::sum);
        return this.measured() ? "<w:tblW w:type=\"pct\" w:w=\"%d\" />%s<w:tblLayout w:type=\"fixed\" />"
            .formatted((long) Math.rint(WHOLE * total), indentation)
            : "<w:tblW w:type=\"auto\" w:w=\"0\" />" + indentation;
    }

    /**
     * Writes the grid of the table, one column of it for each column.
     *
     * @return the grid
     */
    String grid() {
        int count = this.widths().size();
        return this.widths().stream()
            .map(width -> this.measured() ? Math.floor(TEXT * width) : Math.floor(TEXT / count))
            .map(width -> "<w:gridCol w:w=\"%d\" />".formatted((long) width.doubleValue()))
            .collect(Collectors.joining("", "<w:tblGrid>", "</w:tblGrid>"));
    }

    private boolean measured() {
        return this.widths().stream().anyMatch(width -> width != 0);
    }
}
