package eu.ciechanowiec.adocent.rule.prose.mechanics;

/**
 * The extent of an aside in parentheses within its sentence.
 *
 * @param start the offset of the opening parenthesis
 * @param end   the offset after the closing parenthesis
 */
record Aside(int start, int end) {
}
