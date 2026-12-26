package eu.ciechanowiec.adocent.document.tree;

import org.asciidoctor.ast.StructuralNode;

/**
 * What the parser holds about one item of a list.
 *
 * <p>The parser names an item of a list with a name the model names too, so what a builder needs of
 * a parsed item is read out of the parsed node once, here, rather than wherever an item is built.
 *
 * @param node    the parsed node the item was read from
 * @param marker  the marker the item is written with
 * @param source  the item as it was written, its own wording and its continuations together
 * @param wording whether the item carries wording written on its own line
 */
record ParsedItem(StructuralNode node, String marker, String source, boolean wording) {
}
