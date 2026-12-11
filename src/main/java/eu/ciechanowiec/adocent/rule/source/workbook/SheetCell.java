package eu.ciechanowiec.adocent.rule.source.workbook;

/**
 * One cell of an archived workbook, where it stands and the text the file stores for it.
 *
 * <p>The text is what the file itself carries for the cell rather than anything worked out from it,
 * which is the stored number of a cell of the office format and the shown text of a cell of the open
 * format, since the one keeps no shown text for a number and the other keeps it beside the number.
 * A number is marked as one, because a part of a number is a different number.
 *
 * @param sheet   the position of the sheet among the worksheets of the workbook, from 0
 * @param rows    the rows the cell covers
 * @param columns the columns the cell covers
 * @param text    the text of the cell
 * @param numeric whether the cell holds a number, a date, a time or a truth value
 */
public record SheetCell(int sheet, GridStretch rows, GridStretch columns, String text, boolean numeric) {
}
