package eu.ciechanowiec.adocent.api;

/**
 * One direct-body paragraph occurrence, including repeated includes at separate native positions.
 *
 * @param paragraph the paragraph value
 * @param position  the one-based position in the expanded sources
 * @param lineCount the full native source extent, including lines across include boundaries
 */
public record BodyParagraph(Paragraph paragraph, int position, int lineCount) {
}
