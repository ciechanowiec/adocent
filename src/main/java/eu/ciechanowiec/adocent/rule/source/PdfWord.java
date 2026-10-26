package eu.ciechanowiec.adocent.rule.source;

import java.util.regex.Pattern;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * One word of the PDF text layer with the rectangle Poppler measured around its glyphs.
 *
 * @param text the characters of the word
 * @param box  its rectangle, measured downward from the top of the page
 */
record PdfWord(String text, Box box) {

    private static final Pattern SUPERSCRIPT = Pattern.compile("[0-9\\p{Ll}]+");

    private static final double HEIGHT_RATIO = 0.75;

    private static final double RISE_RATIO = 0.2;

    private static final double ADJACENT_RATIO = 0.15;

    /**
     * Reads the word opening at the cursor, without fetching external markup.
     *
     * @param read the cursor at a word element
     * @return its characters and geometry
     * @throws XMLStreamException when its text cannot be read
     */
    static PdfWord of(XMLStreamReader read) throws XMLStreamException {
        Box bounds = new Box(
            coordinate(read, "xMin"), coordinate(read, "yMin"),
            coordinate(read, "xMax"), coordinate(read, "yMax")
        );
        return new PdfWord(read.getElementText(), bounds);
    }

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

    private static double coordinate(XMLStreamReader read, String name) {
        return new MarkupCursor(read).attribute(name).map(Double::parseDouble)
            .orElseThrow(() -> new IllegalArgumentException("A PDF word has no coordinate: " + name));
    }

    /**
     * The edges of a word in page coordinates.
     *
     * @param left   the left edge
     * @param top    the top edge
     * @param right  the right edge
     * @param bottom the bottom edge
     */
    record Box(double left, double top, double right, double bottom) {

        double height() {
            return this.bottom() - this.top();
        }
    }
}
