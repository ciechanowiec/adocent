package eu.ciechanowiec.adocent.rule.source.pdf;

import java.util.regex.Pattern;

/**
 * One word of the PDF text layer with the rectangle around its glyphs, from the ascent to the descent of its font.
 *
 * @param text the characters of the word
 * @param box  its rectangle, measured downward from the top of the page
 */
record PdfWord(String text, PdfBounds box) {

    private static final Pattern SUPERSCRIPT = Pattern.compile("[0-9\\p{Ll}]+");

    private static final double HEIGHT_RATIO = 0.75;

    private static final double RISE_RATIO = 0.2;

    private static final double ADJACENT_RATIO = 0.15;

    /**
     * Distinguishes a smaller raised run from small text that shares the ordinary baseline.
     *
     * @param baseline the preceding word on the ordinary baseline
     * @return whether this word is a superscript relative to it
     */
    boolean raised(PdfWord baseline) {
        return SUPERSCRIPT.matcher(this.text()).matches()
            && this.box().height() <= baseline.box().height() * HEIGHT_RATIO
            && baseline.box().bottom() - this.box().bottom() > baseline.box().height() * RISE_RATIO;
    }

    /**
     * Distinguishes attached punctuation or another raised run from the next separated word.
     *
     * @param previous the word immediately before this one
     * @return whether the rectangles meet closely enough to belong to one written token
     */
    boolean attached(PdfWord previous) {
        return this.box().left() - previous.box().right() < previous.box().height() * ADJACENT_RATIO;
    }
}
