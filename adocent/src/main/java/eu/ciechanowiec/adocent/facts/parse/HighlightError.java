package eu.ciechanowiec.adocent.facts.parse;

/**
 * The first text of a native source block that the selected Rouge highlighter lexes as an error.
 *
 * <p>This typed fact is attached to the native source node by the application. An authored scalar
 * attribute cannot impersonate it. Rouge emits such text as an error token, which the rendered page
 * shows in the highlighter's error colors.
 *
 * @param line   the zero-based line of the text Rouge received
 * @param column the zero-based column of the error within that line
 */
public record HighlightError(int line, int column) {
}
