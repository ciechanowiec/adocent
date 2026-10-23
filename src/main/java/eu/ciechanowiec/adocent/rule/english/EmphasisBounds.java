package eu.ciechanowiec.adocent.rule.english;

/**
 * The zero-based, end-exclusive bounds of emphasized content.
 *
 * @param start the first content character
 * @param end   one past the last content character
 */
record EmphasisBounds(int start, int end) {
}
