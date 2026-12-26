package eu.ciechanowiec.adocent.document.tree;

import org.asciidoctor.ast.Cell;

/**
 * A native cell on the physical grid, independent of its ordinal native column descriptor.
 *
 * @param node   the native cell
 * @param row    its one-based row
 * @param column its one-based physical starting column
 * @param header whether it supplies a column header
 */
record GridCell(Cell node, int row, int column, boolean header) {
}
