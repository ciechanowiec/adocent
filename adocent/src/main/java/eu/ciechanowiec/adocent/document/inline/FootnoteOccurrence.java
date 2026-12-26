package eu.ciechanowiec.adocent.document.inline;

/**
 * One complete native footnote macro at its offsets in the expanded source.
 *
 * @param start      the offset of the macro opener
 * @param bodyStart  the offset immediately after the opening bracket
 * @param end        the offset immediately after the closing bracket
 * @param identifier the declared or reused native footnote name
 */
public record FootnoteOccurrence(int start, int bodyStart, int end, String identifier) {
}
