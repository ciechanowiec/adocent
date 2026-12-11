package eu.ciechanowiec.adocent.rule.source.workbook;

/**
 * Where the text of one cell stands in the searched text of its workbook.
 *
 * @param cell  the cell, with its text
 * @param start the offset its text starts at
 * @param end   the offset just past its text
 */
record CellSpan(SheetCell cell, int start, int end) {
}
