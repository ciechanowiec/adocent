package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The most one workbook is read into: how many cells, and how many characters of text.
 *
 * <p>A workbook is small on disk and can be large once read, because one shared string may be named
 * by any number of cells and one worksheet part by any number of sheets. Reading a workbook built
 * that way would take whatever memory there is and end the whole run with it. A workbook that asks
 * for more than these limits is therefore read as no text at all, which the rules report as a source
 * to be verified by eye, the way they report any other source no text comes out of.
 *
 * <p>A cell counts only when it has text, since a cell holding nothing but formatting takes no place
 * in the text. The limits are two million cells with text and thirty-two million characters, which
 * a data export of two hundred thousand rows of ten columns stays within, read in 128 MiB of heap.
 * The same character limit holds for any one piece of text while it is read, and for the table of
 * shared strings of a workbook.
 */
public final class CellBudget {

    /**
     * The most cells one workbook is read into.
     */
    public static final long CELLS = 2_000_000;

    /**
     * The most characters of text one workbook is read into.
     */
    public static final long CHARACTERS = 32_000_000;

    private final AtomicLong cells;

    private final AtomicLong characters;

    /**
     * Opens an unspent budget for one workbook.
     */
    public CellBudget() {
        this.cells = new AtomicLong();
        this.characters = new AtomicLong();
    }

    /**
     * Charges one cell and its text to the budget.
     *
     * @param text the text of the cell about to be kept, collapsed
     * @throws IOException when the workbook has asked for more than the budget allows
     */
    public void cell(CharSequence text) throws IOException {
        within(this.cells.incrementAndGet() <= CELLS);
        this.aside(text);
    }

    /**
     * Charges text that belongs to no cell to the budget.
     *
     * @param text the text about to be kept, collapsed
     * @throws IOException when the workbook has asked for more than the budget allows
     */
    public void aside(CharSequence text) throws IOException {
        within(this.characters.addAndGet(text.length()) <= CHARACTERS);
    }

    /**
     * Adds text to a piece of text being read, refusing a piece that grows past the character limit
     * before the piece is ever charged.
     *
     * @param text  the piece of text being read
     * @param added the text to add to it
     * @throws IOException when the piece would hold more characters than a workbook is read into
     */
    public static void extended(StringBuilder text, CharSequence added) throws IOException {
        within(text.length() + (long) added.length() <= CHARACTERS);
        text.append(added);
    }

    private static void within(boolean allowed) throws IOException {
        if (!allowed) {
            throw new IOException(
                "The workbook holds more than %d cells or %d characters of text".formatted(CELLS, CHARACTERS)
            );
        }
    }
}
