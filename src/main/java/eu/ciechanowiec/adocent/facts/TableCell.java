package eu.ciechanowiec.adocent.facts;

/**
 * The text of one cell of a table, with the place of the cell in its table.
 *
 * <p>Cell text is body prose, so the prose rules read it. The row and column numbers are one based
 * and count every row of the table, the header row included, which is what lets a finding name the
 * cell rather than only the line it sits on.
 *
 * @param text   the wording of the cell after attribute references have been filled in
 * @param row    the one-based number of the row the cell sits in
 * @param column the one-based number of the column the cell sits in
 * @param header whether the cell belongs to the header row of its table
 * @param span   the place in the sources the cell text was written at
 */
public record TableCell(String text, int row, int column, boolean header, SourceSpan span)
                       implements DocumentElement {
}
