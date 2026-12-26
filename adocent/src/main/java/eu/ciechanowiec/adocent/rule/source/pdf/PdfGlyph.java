package eu.ciechanowiec.adocent.rule.source.pdf;

import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.text.TextPosition;
import org.jspecify.annotations.Nullable;

/**
 * What one glyph of a PDF text layer says about the word it belongs to: its characters, the size it is
 * drawn at, the room its font takes above and below the baseline, and whether it starts a word of its own.
 */
@UtilityClass
final class PdfGlyph {

    private static final double ASCENT = 0.95;

    private static final double DESCENT = -0.35;

    private static final double LARGEST_ASCENT = 1.5;

    private static final double LOWEST_DESCENT = -1.0;

    private static final double EM = 1000.0;

    private static final double SHIFT = 0.2;

    private static final double SMALLER = 0.8;

    private static final double LARGER = 1.25;

    private static final double GAP = 0.1;

    private static final double SMALLEST_SIZE = 0.01;

    private static final String NOTHING = "";

    /**
     * Gives the characters the font maps a glyph to.
     *
     * @param position the glyph
     * @return its characters, empty where the font maps it to none
     */
    static String unicode(TextPosition position) {
        return Optional.ofNullable(position.getUnicode()).orElse(NOTHING);
    }

    /**
     * Gives the size a glyph is drawn at, which the scale of the text rendering matrix gives. The font size
     * the content stream states can differ from it by the scale of the page around the text.
     *
     * @param position the glyph
     * @return the size in points
     */
    static double size(TextPosition position) {
        double scale = Math.abs(position.getYScale());
        return scale > 0 ? scale : position.getHeightDir();
    }

    /**
     * Gives the ascent and the descent of a font as fractions of its size, from its descriptor where the
     * descriptor states them and the values a text extractor falls back on where it does not.
     *
     * @param font the font of a glyph, absent where the document names none
     * @return the ascent, then the descent
     */
    static double[] metrics(@Nullable PDFont font) {
        Optional<PDFontDescriptor> descriptor = Optional.ofNullable(font).map(PDFont::getFontDescriptor);
        double ascent = descriptor.map(PDFontDescriptor::getAscent).filter(value -> value > 0)
            .map(value -> Math.min(value / EM, LARGEST_ASCENT)).orElse(ASCENT);
        double descent = descriptor.map(PDFontDescriptor::getDescent).filter(value -> value < 0)
            .map(value -> Math.max(value / EM, LOWEST_DESCENT)).orElse(DESCENT);
        return new double[] {ascent, descent};
    }

    /**
     * Says whether characters are spaces of any kind, the no-break spaces included.
     *
     * @param unicode the characters of a glyph
     * @return whether every one of them is a space
     */
    static boolean blank(String unicode) {
        return unicode.codePoints().allMatch(PdfGlyph::space);
    }

    /**
     * Says whether a glyph starts a word of its own after the one before it: where the baseline or the size
     * changes, and, where the gaps are measured, where the gap between them is wide enough for a space.
     *
     * @param previous the glyph before
     * @param next     the glyph after
     * @param measured whether a gap counts, which it does where the reader's own spaces are unknown
     * @return whether the glyph after starts a word
     */
    static boolean shifted(TextPosition previous, TextPosition next, boolean measured) {
        double size = Math.max(size(previous), SMALLEST_SIZE);
        double ratio = size(next) / size;
        double gap = next.getXDirAdj() - (previous.getXDirAdj() + previous.getWidthDirAdj());
        boolean moved = Math.abs(next.getYDirAdj() - previous.getYDirAdj()) > SHIFT * size;
        boolean resized = ratio < SMALLER || ratio > LARGER;
        boolean spaced = measured && gap > GAP * size;
        return moved || resized || spaced;
    }

    private static boolean space(int character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character);
    }
}
