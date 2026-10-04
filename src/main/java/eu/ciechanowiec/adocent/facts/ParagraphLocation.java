package eu.ciechanowiec.adocent.facts;

/**
 * The physical diagnostic span and complete expanded-source extent of one native paragraph.
 *
 * <p>A physical span can repeat when a file is included twice or stop at an include boundary.
 * The expanded position keeps the paragraph's own occurrence distinct from those other uses.
 *
 * @param span       the physical diagnostic span
 * @param position   the one-based expanded source position
 * @param lineCount  the number of source lines in the paragraph
 * @param lastColumn the inclusive final source column
 */
public record ParagraphLocation(SourceSpan span, int position, int lineCount, int lastColumn) {
}
