package eu.ciechanowiec.adocent.rule.markup.anchor;

/**
 * A place in the expanded source that a paragraph or list starts at.
 *
 * @param line   the one-based expanded source line
 * @param column the one-based column on that line
 */
record SourcePlace(int line, int column) {
}
