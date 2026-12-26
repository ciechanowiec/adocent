package eu.ciechanowiec.adocent.rule.source.workbook;

/**
 * A run of consecutive rows or columns of a sheet, numbered from 1 as the sheet shows them.
 *
 * <p>One cell covers one row and one column. A cell a workbook writes once and repeats covers every
 * row and column it is repeated over, and a locator naming a range of rows covers all of them.
 *
 * @param first the number of the first row or column of the run
 * @param last  the number of the last row or column of the run
 */
public record GridStretch(int first, int last) {

    /**
     * Gives the run of one row or column.
     *
     * @param number the number of that row or column
     * @return the run
     */
    public static GridStretch of(int number) {
        return new GridStretch(number, number);
    }

    /**
     * Says whether this run and another share a row or column.
     *
     * @param other the other run
     * @return whether they meet
     */
    boolean meets(GridStretch other) {
        return this.first() <= other.last() && other.first() <= this.last();
    }
}
