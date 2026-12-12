package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Cell;
import eu.ciechanowiec.adocent.convert.docx.writer.body.CellContinuation;
import eu.ciechanowiec.adocent.convert.docx.writer.body.CellStart;
import eu.ciechanowiec.adocent.convert.docx.writer.body.GridSlot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The placing of the rows of one section of a table, its head or its body, on the grid of its columns.
 *
 * <p>Each row is placed from the first column on. A column a cell from a row above still covers is
 * passed over, and the place that cell continues in is written in the column it starts at. Every
 * other column takes the next cell of the row, which spans as many of the columns from there as it
 * asks for, up to the first one still covered and the last of the table. A cell spans as many rows as
 * it asks for, at least one and at most the rows left in the section. A row holding fewer cells than
 * the columns need is filled with empty cells, and the cells a row holds beyond them are not written.
 */
public final class RowPlacement {

    /*
     * The rows each column is covered for from the row being placed on, one when only that row.
     */
    private final int[] covered;

    /*
     * The number of columns the cell starting in each column spans, zero where no cell starts.
     */
    private final int[] spans;

    private RowPlacement(int columns) {
        this.covered = new int[columns];
        this.spans = new int[columns];
        Arrays.fill(this.covered, 1);
    }

    /**
     * Places the rows of one section.
     *
     * @param rows    the cells of each row, in order
     * @param columns the number of columns of the table
     * @return the cells of each row as they are written
     */
    public static List<List<GridSlot>> placed(List<List<Cell>> rows, int columns) {
        RowPlacement placement = new RowPlacement(columns);
        return IntStream.range(0, rows.size()).mapToObj(index -> placement.row(rows.get(index), rows.size() - index))
            .toList();
    }

    private List<GridSlot> row(List<Cell> cells, int remaining) {
        List<GridSlot> slots = new ArrayList<>();
        Iterator<Cell> pending = cells.iterator();
        int column = 0;
        while (column < this.covered.length) {
            column = this.covered[column] > 1 ? this.passed(column, slots)
                : this.started(column, next(pending), remaining, slots);
        }
        return List.copyOf(slots);
    }

    private static Cell next(Iterator<Cell> pending) {
        return pending.hasNext() ? pending.next() : Cell.empty();
    }

    private int passed(int column, List<GridSlot> slots) {
        if (this.spans[column] > 0) {
            slots.add(new CellContinuation(this.spans[column]));
        }
        this.covered[column]--;
        return column + 1;
    }

    private int started(int column, Cell cell, int remaining, List<GridSlot> slots) {
        int width = Math.clamp(cell.width(), 1, this.free(column));
        int height = Math.clamp(cell.height(), 1, remaining);
        slots.add(new CellStart(cell, column, width, height));
        Arrays.fill(this.covered, column, column + width, height);
        Arrays.fill(this.spans, column, column + width, 0);
        this.spans[column] = width;
        return column + width;
    }

    private int free(int column) {
        int end = column;
        while (end < this.covered.length && this.covered[end] == 1) {
            end++;
        }
        return end - column;
    }
}
