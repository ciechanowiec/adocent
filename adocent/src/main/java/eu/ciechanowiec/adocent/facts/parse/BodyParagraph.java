package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.Paragraph;

/**
 * One native paragraph occurrence, including repeated includes at separate native positions.
 *
 * @param paragraph  the paragraph value
 * @param position   the one-based position in the expanded sources
 * @param lineCount  the full native source extent, including lines across include boundaries
 * @param lastColumn the final native source column before diagnostic span clipping
 */
public record BodyParagraph(Paragraph paragraph, int position, int lineCount, int lastColumn) {
}
