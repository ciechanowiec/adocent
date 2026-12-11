package eu.ciechanowiec.adocent.rule.source.workbook;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Where every cell of a workbook stands in the grid and in the searched text, kept as numbers.
 *
 * <p>A workbook worth quoting holds hundreds of thousands of cells, and an object for each of them
 * would cost many times what the cell's place takes to write down. Each cell is therefore eight
 * whole numbers in a block of numbers: its sheet, the rows and columns it covers, where its text
 * starts and ends, and whether it holds a number. The blocks are filled in the order the cells are
 * added, and a block once filled is never changed.
 */
public final class CellTable {

    private static final int FIELDS = 8;

    private static final int SHIFT = 12;

    private static final int CHUNK = 1 << SHIFT;

    private static final int MASK = CHUNK - 1;

    private static final int SHEET = 0;

    private static final int FIRST_ROW = 1;

    private static final int LAST_ROW = 2;

    private static final int FIRST_COLUMN = 3;

    private static final int LAST_COLUMN = 4;

    private static final int START = 5;

    private static final int END = 6;

    private static final int NUMERIC = 7;

    private final List<int[]> blocks;

    private final AtomicInteger size;

    /**
     * Opens an empty table.
     */
    CellTable() {
        this.blocks = new ArrayList<>();
        this.size = new AtomicInteger();
    }

    /**
     * Adds a cell whose text stands at the end of the searched text so far.
     *
     * @param cell  the cell
     * @param start the offset its text starts at
     * @param end   the offset just past its text
     */
    void add(SheetCell cell, int start, int end) {
        int index = this.size.getAndIncrement();
        if ((index & MASK) == 0) {
            this.blocks.add(new int[CHUNK * FIELDS]);
        }
        int[] block = this.blocks.get(index >>> SHIFT);
        int at = (index & MASK) * FIELDS;
        block[at + SHEET] = cell.sheet();
        block[at + FIRST_ROW] = cell.rows().first();
        block[at + LAST_ROW] = cell.rows().last();
        block[at + FIRST_COLUMN] = cell.columns().first();
        block[at + LAST_COLUMN] = cell.columns().last();
        block[at + START] = start;
        block[at + END] = end;
        block[at + NUMERIC] = Boolean.compare(cell.numeric(), false);
    }

    /**
     * Gives how many cells the table holds.
     *
     * @return the number of cells
     */
    public int size() {
        return this.size.get();
    }

    /**
     * Gives the sheet of a cell.
     *
     * @param index the position of the cell in the table
     * @return the position of its sheet among the worksheets
     */
    int sheet(int index) {
        return this.field(index, SHEET);
    }

    /**
     * Gives the rows a cell covers.
     *
     * @param index the position of the cell in the table
     * @return the rows
     */
    GridStretch rows(int index) {
        return new GridStretch(this.field(index, FIRST_ROW), this.field(index, LAST_ROW));
    }

    /**
     * Gives the columns a cell covers.
     *
     * @param index the position of the cell in the table
     * @return the columns
     */
    GridStretch columns(int index) {
        return new GridStretch(this.field(index, FIRST_COLUMN), this.field(index, LAST_COLUMN));
    }

    /**
     * Gives where the text of a cell starts in the searched text.
     *
     * @param index the position of the cell in the table
     * @return the offset
     */
    int start(int index) {
        return this.field(index, START);
    }

    /**
     * Gives where the text of a cell ends in the searched text.
     *
     * @param index the position of the cell in the table
     * @return the offset just past its text
     */
    int end(int index) {
        return this.field(index, END);
    }

    /**
     * Says whether a cell holds a number, a date, a time or a truth value.
     *
     * @param index the position of the cell in the table
     * @return whether it does
     */
    boolean numeric(int index) {
        return this.field(index, NUMERIC) != 0;
    }

    /**
     * Says whether a cell stands where an address names on a given sheet.
     *
     * @param index   the position of the cell in the table
     * @param sheet   the position of the sheet the address resolved to
     * @param address the address
     * @return whether the cell lies on that sheet within the rows and columns the address names
     */
    boolean within(int index, int sheet, SheetAddress address) {
        return this.sheet(index) == sheet
            && this.rows(index).meets(address.rows())
            && this.columns(index).meets(address.columns());
    }

    /**
     * Says whether a character of the searched text belongs to the text of a cell.
     *
     * @param index  the position of the cell in the table
     * @param offset the offset of the character
     * @return whether it lies from the start of the text of the cell up to, and not including, its end
     */
    boolean holds(int index, int offset) {
        return this.start(index) <= offset && offset < this.end(index);
    }

    /**
     * Says whether an occurrence starting or ending at an offset would cut the number of a cell.
     *
     * @param index  the position of the cell in the table
     * @param offset an offset inside the text of that cell
     * @return whether the cell holds a number and the offset lies strictly inside its text
     */
    boolean cuts(int index, int offset) {
        return this.numeric(index) && offset > this.start(index) && offset < this.end(index);
    }

    private int field(int index, int field) {
        return this.blocks.get(index >>> SHIFT)[(index & MASK) * FIELDS + field];
    }
}
