package eu.ciechanowiec.adocent.convert.docx.writer.body;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The columns of one table and its rows, placed on the grid of the columns.
 *
 * <p>The header rows are written first, each marked as a row that repeats at the top of every page
 * the table runs onto, and the table tells a word processor that its first row is a header exactly
 * when it has a header row. The body rows follow.
 *
 * @param columns the columns of the table
 * @param head    the cells of each header row
 * @param body    the cells of each body row
 */
public record TableGrid(TableColumns columns, List<List<GridSlot>> head, List<List<GridSlot>> body) {

    private static final String HEADER = "<w:trPr><w:tblHeader w:val=\"on\" /></w:trPr>";

    /**
     * Copies the rows so that the grid holds what it was given and nothing reaches them after.
     */
    public TableGrid {
        head = List.copyOf(head);
        body = List.copyOf(body);
    }

    /**
     * Writes which parts of the table a word processor sets apart by the look of the table style.
     *
     * @return the element of the table properties
     */
    String look() {
        boolean headed = !this.head().isEmpty();
        return ("<w:tblLook w:firstRow=\"%s\" w:lastRow=\"0\" w:firstColumn=\"0\" w:lastColumn=\"0\""
            + " w:noHBand=\"0\" w:noVBand=\"0\" w:val=\"%s\" />").formatted(
                headed ? "1" : "0", headed ? "0020" : "0000"
            );
    }

    /**
     * Writes the rows of the table, in order.
     *
     * @param body the body the table is written into
     * @return the rows
     */
    String rows(Body body) {
        return this.section(this.head(), HEADER, body) + this.section(this.body(), "", body);
    }

    /**
     * Gives what the cells hold as plain text.
     *
     * @return the text of every cell, in order
     */
    String text() {
        return Stream.concat(this.head().stream(), this.body().stream()).flatMap(List::stream).map(GridSlot::text)
            .collect(Collectors.joining());
    }

    private String section(List<List<GridSlot>> rows, String properties, Body body) {
        return rows.stream().map(
            row -> "<w:tr>" + properties + row.stream().map(slot -> slot.markup(body, this.columns()))
                .collect(Collectors.joining()) + "</w:tr>"
        ).collect(Collectors.joining());
    }
}
