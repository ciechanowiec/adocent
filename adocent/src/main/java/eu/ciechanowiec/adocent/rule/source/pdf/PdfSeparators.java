package eu.ciechanowiec.adocent.rule.source.pdf;

import java.text.Normalizer;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.apache.pdfbox.text.TextPosition;

/**
 * The spaces the PDF reader inferred in a line, found by walking the line text it hands over alongside the
 * glyphs the line was read from.
 *
 * <p>The reader writes a space wherever it took a gap between two glyphs for one, and that space has no
 * glyph of its own. The glyphs carry the characters their font maps them to, and the line text carries the
 * same characters with the presentation forms decomposed, so both are compared decomposed. A line whose text
 * is reordered, as a right-to-left line is, cannot be walked this way and yields no answer.
 */
@UtilityClass
final class PdfSeparators {

    private static final int PRESENTATION_FIRST = 0xFB00;

    private static final int PRESENTATION_LAST = 0xFDFF;

    private static final int CONTEXTUAL_FIRST = 0xFE70;

    private static final int CONTEXTUAL_LAST = 0xFEFF;

    private static final int UNALIGNED = -1;

    /**
     * Finds the glyphs an inferred space precedes.
     *
     * @param written   the line text the reader handed over
     * @param positions the glyphs the line was read from
     * @return for each glyph whether an inferred space precedes it, or nothing where the text and the glyphs
     *         cannot be aligned
     */
    static Optional<boolean[]> of(String written, List<TextPosition> positions) {
        boolean[] breaks = new boolean[positions.size()];
        int at = 0;
        for (int index = 0; index < positions.size() && at != UNALIGNED; index++) {
            String unicode = decomposed(PdfGlyph.unicode(positions.get(index)));
            int next = started(written, at, unicode);
            breaks[index] = next > at;
            at = advanced(written, next, unicode);
        }
        boolean walked = at != UNALIGNED;
        return Optional.of(breaks).filter(_ -> walked);
    }

    /**
     * Decomposes the presentation forms the reader decomposes in the line text it hands over: the Latin,
     * Armenian, Hebrew and Arabic ligatures and the Arabic contextual forms.
     *
     * @param characters the characters to decompose
     * @return the characters with every presentation form decomposed
     */
    static String decomposed(String characters) {
        StringBuilder out = new StringBuilder(characters.length());
        characters.codePoints().forEach(character -> appendDecomposed(out, character));
        return out.toString();
    }

    /*
     * Where the characters of a glyph start in the line text: past the inferred space before them, which
     * only a glyph carrying a character other than a space can have.
     */
    private static int started(String written, int at, String unicode) {
        return skippable(unicode) ? skipped(written, at) : at;
    }

    /*
     * Where the walk goes on after a glyph, or the mark that the line text does not carry its characters.
     */
    private static int advanced(String written, int next, String unicode) {
        return aligned(written, next, unicode) ? consumed(written, next, unicode) : UNALIGNED;
    }

    /*
     * Only a glyph carrying a character other than a space can be preceded by an inferred space.
     */
    private static boolean skippable(String unicode) {
        return !unicode.isEmpty() && !PdfGlyph.blank(unicode);
    }

    private static boolean aligned(String written, int at, String unicode) {
        return unicode.isEmpty() || decomposed(written.substring(at)).startsWith(unicode);
    }

    private static int skipped(String written, int from) {
        int at = from;
        while (at < written.length() && Character.isWhitespace(written.charAt(at))) {
            at++;
        }
        return at;
    }

    private static int consumed(String written, int from, String unicode) {
        int at = from;
        int matched = 0;
        while (matched < unicode.length() && at < written.length()) {
            matched += decomposed(String.valueOf(written.charAt(at))).length();
            at++;
        }
        return at;
    }

    private static void appendDecomposed(StringBuilder out, int character) {
        if (presentation(character)) {
            out.append(Normalizer.normalize(Character.toString(character), Normalizer.Form.NFKC));
        } else {
            out.appendCodePoint(character);
        }
    }

    private static boolean presentation(int character) {
        boolean ligature = character >= PRESENTATION_FIRST && character <= PRESENTATION_LAST;
        boolean contextual = character >= CONTEXTUAL_FIRST && character <= CONTEXTUAL_LAST;
        return ligature || contextual;
    }
}
