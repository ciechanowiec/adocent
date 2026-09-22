package eu.ciechanowiec.adocent.api;

/**
 * One native paragraph occurrence, including repeated includes at separate native positions.
 *
 * @param paragraph  the paragraph value
 * @param position   the one-based position in the expanded sources
 * @param lineCount  the full native source extent, including lines across include boundaries
 * @param lastColumn the final native source column before diagnostic span clipping
 */
public record BodyParagraph(Paragraph paragraph, int position, int lineCount, int lastColumn) {

    /**
     * Preserves a body occurrence whose final column is supplied by its diagnostic span.
     *
     * @param paragraph the paragraph value
     * @param position  the expanded source position
     * @param lineCount the full source line count
     */
    public BodyParagraph(Paragraph paragraph, int position, int lineCount) {
        this(paragraph, position, lineCount, paragraph.span().endColumn());
    }
}
