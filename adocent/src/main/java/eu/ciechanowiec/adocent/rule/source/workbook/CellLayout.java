package eu.ciechanowiec.adocent.rule.source.workbook;

import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The text of a workbook laid out cell by cell while the workbook is read.
 *
 * <p>A cell is a cell only when it has text: a cell whose text collapses to nothing, such as one that
 * holds only formatting, takes no place in the text, is not counted, and is not kept. Every other
 * cell is charged to the budget of the workbook, and its text is set one space after the text before
 * it. The formats write their cells in the order of the grid, so the text is laid out in that order
 * as it is read. A workbook that writes them out of order is laid out again in the order of the grid
 * once it has been read, from the text it already laid out.
 */
public final class CellLayout {

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final String SPACE = " ";

    private static final int ROW_BITS = 21;

    private static final int COLUMN_BITS = 16;

    private final StringWriter text;

    private final CellTable table;

    private final List<String> outside;

    private final CellBudget budget;

    private final AtomicBoolean ordered;

    private final AtomicLong last;

    /**
     * Opens an empty layout with an unspent budget.
     */
    public CellLayout() {
        this.text = new StringWriter();
        this.table = new CellTable();
        this.outside = new ArrayList<>();
        this.budget = new CellBudget();
        this.ordered = new AtomicBoolean(true);
        this.last = new AtomicLong(Long.MIN_VALUE);
    }

    /**
     * Keeps a cell that has text, charging it to the budget.
     *
     * @param cell the cell as the reader found it
     * @throws IOException when the workbook asks for more than the budget allows
     */
    public void add(SheetCell cell) throws IOException {
        String piece = collapsed(cell.text());
        if (!piece.isEmpty()) {
            this.budget.cell(piece);
            this.ordered.compareAndSet(true, this.last.getAndSet(key(cell)) <= key(cell));
            this.placed(cell, piece);
        }
    }

    /**
     * Keeps text of the workbook that belongs to no cell, charging it to the budget.
     *
     * @param written the text
     * @throws IOException when the workbook asks for more than the budget allows
     */
    void aside(CharSequence written) throws IOException {
        String piece = collapsed(written);
        if (!piece.isEmpty()) {
            this.budget.aside(piece);
            this.outside.add(piece);
        }
    }

    /**
     * Finishes the layout.
     *
     * @param sheets the names of the worksheets, in the order the workbook lists them
     * @return the cells with the text they make, the text outside every cell following the last cell
     */
    public WorkbookCells laid(List<String> sheets) {
        CellLayout grid = this.ordered.get() ? this : this.sorted();
        this.outside.forEach(piece -> appended(grid.text, piece));
        return new WorkbookCells(grid.text.toString(), sheets, grid.table);
    }

    /*
     * The cells laid out again in the order of the grid, cells in one place keeping the order they
     * were read in, each taking its text from where it was first laid out.
     */
    private CellLayout sorted() {
        CellLayout grid = new CellLayout();
        IntStream.range(0, this.table.size())
            .boxed()
            .sorted(Comparator.comparingLong(this::key))
            .forEach(
                index -> grid.placed(
                    new SheetCell(
                        this.table.sheet(index), this.table.rows(index), this.table.columns(index), "",
                        this.table.numeric(index)
                    ),
                    this.text.getBuffer().substring(this.table.start(index), this.table.end(index))
                )
            );
        return grid;
    }

    private void placed(SheetCell cell, String piece) {
        appended(this.text, piece);
        int end = this.text.getBuffer().length();
        this.table.add(cell, end - piece.length(), end);
    }

    private long key(int index) {
        return key(this.table.sheet(index), this.table.rows(index).first(), this.table.columns(index).first());
    }

    private static long key(SheetCell cell) {
        return key(cell.sheet(), cell.rows().first(), cell.columns().first());
    }

    /*
     * Rows and columns never pass the numbers just past the grid, so a sheet, a row and a column
     * pack into one number that orders the way the grid does.
     */
    private static long key(long sheet, long row, long column) {
        return (sheet << (ROW_BITS + COLUMN_BITS)) | (row << COLUMN_BITS) | column;
    }

    private static void appended(StringWriter text, String piece) {
        if (!text.getBuffer().isEmpty()) {
            text.append(SPACE);
        }
        text.append(piece);
    }

    /**
     * Collapses text the way the whole-file search collapses it.
     *
     * @param text the text
     * @return the text with every run of whitespace a single space, and none at either end
     */
    static String collapsed(CharSequence text) {
        return RUN.matcher(text).replaceAll(SPACE).strip();
    }
}
