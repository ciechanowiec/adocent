package eu.ciechanowiec.adocent.convert.docx.writer.body;

import java.util.List;
import java.util.Optional;

/**
 * One cell of a table, as DocBook gives it, before it is placed on the grid of the table.
 *
 * <p>The rows and columns a cell asks to span are only what it asks for: where it is placed decides
 * how many it is given.
 *
 * @param alignment the alignment the cell sets, or nothing when it takes the one of its column
 * @param height    the number of rows the cell asks to span
 * @param width     the number of columns the cell asks to span
 * @param blocks    the blocks the cell holds
 */
public record Cell(Optional<String> alignment, int height, int width, List<Block> blocks) {

    /**
     * Copies the blocks so that the cell holds what it was given and nothing reaches them after.
     */
    public Cell {
        blocks = List.copyOf(blocks);
    }

    /**
     * Gives the cell that fills a row holding fewer cells than the table has columns.
     *
     * @return a cell holding nothing that spans one row and one column
     */
    public static Cell empty() {
        return new Cell(Optional.empty(), 1, 1, List.of());
    }
}
