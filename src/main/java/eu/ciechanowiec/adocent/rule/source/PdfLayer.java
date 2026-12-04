package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.airness.Justification;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * The text layer of a PDF read word by word, with the box of every word, a line feed ending each line and
 * a form feed ending each page.
 *
 * <p>The lines are read in the order the document draws them, which is the order the producer wrote the
 * text in. Reading them sorted by their place on the page instead runs the lines of two columns together
 * and puts the running head of a page into its sentences.
 *
 * <p>A word ends at a space the document draws, at a space the reader infers from a gap, and where the
 * baseline or the size of the text changes, which is what keeps a raised footnote number or exponent a
 * word of its own. A no-break space separates words like any other space. A glyph the font maps to no
 * character belongs to the ligature before it and ends no word, and a control code a font maps a glyph to
 * stands for no wording and is dropped.
 *
 * <p>A word's box runs from the ascent to the descent of its font above and below the baseline, at the size
 * the glyphs are drawn at on the page, which is the box a raised word is told apart by.
 */
@SuppressWarnings("regexpmultiline")
@Justification(
    "PDFBox hands the words of a text layer and their positions only to a subclass of PDFTextStripper, "
        + "so the library leaves no alternative to extending it"
)
final class PdfLayer extends PDFTextStripper {

    private static final int LAST_CONTROL = 0x1F;

    private final List<String> text;

    private final List<PdfWord> line;

    /**
     * Prepares a reading in the order the document draws its text.
     *
     * @throws IOException when the reader cannot be set up
     */
    PdfLayer() throws IOException {
        this.text = new ArrayList<>();
        this.line = new ArrayList<>();
        this.setSortByPosition(false);
    }

    /**
     * Gives what the reading collected.
     *
     * @return the text, every line ended by a line feed and every page by a form feed
     */
    String text() {
        return String.join("", this.text);
    }

    @Override
    protected void endPage(PDPage page) {
        this.ended();
        this.text.add("\f");
    }

    @Override
    protected void writeLineSeparator() {
        this.ended();
    }

    @Override
    protected void writeParagraphStart() {
        this.ended();
    }

    @Override
    protected void writeParagraphEnd() {
        this.ended();
    }

    @Override
    protected void writeParagraphSeparator() {
        this.ended();
    }

    @Override
    protected void writeWordSeparator() {
        // A word is a word of the line already, so the separator between two of them writes nothing.
    }

    /*
     * The reader hands over a whole line with a space wherever it inferred one, and a gap is measured only
     * where those spaces cannot be found.
     */
    @Override
    protected void writeString(String written, List<TextPosition> positions) {
        Optional<boolean[]> separated = PdfSeparators.of(written, positions);
        boolean measured = separated.isEmpty();
        List<TextPosition> word = new ArrayList<>();
        for (int index = 0; index < positions.size(); index++) {
            int at = index;
            boolean apart = separated.map(breaks -> breaks[at]).orElse(false);
            word = this.continued(word, positions.get(index), apart, measured);
        }
        this.word(word);
    }

    /*
     * Takes one glyph into the word under way and gives the word under way afterwards. A glyph mapped to
     * no character is passed over, and a space ends the word.
     */
    private List<TextPosition> continued(
        List<TextPosition> word, TextPosition position, boolean apart, boolean measured
    ) {
        String unicode = PdfGlyph.unicode(position);
        if (unicode.isEmpty()) {
            return word;
        }
        return PdfGlyph.blank(unicode) ? this.closed(word) : this.extended(word, position, apart, measured);
    }

    private List<TextPosition> closed(List<TextPosition> word) {
        this.word(word);
        return new ArrayList<>();
    }

    private List<TextPosition> extended(
        List<TextPosition> word, TextPosition position, boolean apart, boolean measured
    ) {
        boolean starts = !word.isEmpty() && (apart || PdfGlyph.shifted(word.getLast(), position, measured));
        List<TextPosition> current = starts ? this.closed(word) : word;
        current.add(position);
        return current;
    }

    private void word(List<TextPosition> positions) {
        StringBuilder characters = new StringBuilder();
        double left = Double.MAX_VALUE;
        double right = -Double.MAX_VALUE;
        double top = Double.MAX_VALUE;
        double bottom = -Double.MAX_VALUE;
        for (TextPosition position : positions) {
            characters.append(PdfGlyph.unicode(position));
            double size = PdfGlyph.size(position);
            double[] metrics = PdfGlyph.metrics(position.getFont());
            double baseline = position.getYDirAdj();
            left = Math.min(left, position.getXDirAdj());
            right = Math.max(right, position.getXDirAdj() + position.getWidthDirAdj());
            top = Math.min(top, baseline - metrics[0] * size);
            bottom = Math.max(bottom, baseline - metrics[1] * size);
        }
        String readable = readable(characters.toString());
        if (!readable.isEmpty()) {
            this.line.add(new PdfWord(readable, new PdfBounds(left, top, right, bottom)));
        }
    }

    private void ended() {
        if (!this.line.isEmpty()) {
            this.text.add(new PdfLine(this.line).text() + "\n");
            this.line.clear();
        }
    }

    private static String readable(String characters) {
        StringBuilder out = new StringBuilder(characters.length());
        PdfSeparators.decomposed(characters).codePoints().filter(character -> character > LAST_CONTROL)
            .forEach(out::appendCodePoint);
        return out.toString();
    }
}
