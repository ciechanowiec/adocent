package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.TableCell;

/**
 * The expanded source context of one native AsciiDoc table cell.
 *
 * @param cell       the existing cell model and original source columns
 * @param firstLine  the first expanded source line of the cell
 * @param lastLine   the last expanded source line occupied by its native content
 * @param lastColumn the final column occupied by the cell on that line
 */
public record MarkupCell(TableCell cell, int firstLine, int lastLine, int lastColumn) {
}
