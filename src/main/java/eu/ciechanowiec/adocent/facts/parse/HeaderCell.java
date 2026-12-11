package eu.ciechanowiec.adocent.facts.parse;

/**
 * A native header cell placed on the table's physical column grid.
 *
 * @param text   the native label after substitutions
 * @param column its one-based physical starting column
 * @param width  the number of columns it covers
 */
public record HeaderCell(String text, int column, int width) {
}
