package eu.ciechanowiec.adocent.rule.markup.syntax;

/**
 * An offset where a further message may start, and what the message before it declared.
 *
 * @param at       the offset after the previous message
 * @param unframed whether the previous message was a request declaring no framing field
 */
record HttpNext(int at, boolean unframed) {
}
