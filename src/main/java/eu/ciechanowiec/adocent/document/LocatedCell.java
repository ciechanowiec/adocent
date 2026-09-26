package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.TableCell;
import org.asciidoctor.ast.Cell;

/**
 * A native cell, its retained source fragment, and its public value model.
 *
 * @param node     the native cell
 * @param fragment the bounded cell source
 * @param model    the public cell value
 */
record LocatedCell(Cell node, SourceFragment fragment, TableCell model) {
}
