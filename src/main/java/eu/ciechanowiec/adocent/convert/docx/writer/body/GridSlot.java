package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * One cell of a row of a table as it is written: either a cell starting in that row, or the place a
 * cell starting in a row above it continues in.
 */
public sealed interface GridSlot permits CellStart, CellContinuation {

    /**
     * Writes the cell.
     *
     * @param body    the body the table is written into
     * @param columns the columns of the table
     * @return the cell of the row
     */
    String markup(Body body, TableColumns columns);

    /**
     * Gives what the cell holds as plain text.
     *
     * @return the text of the cell
     */
    String text();
}
