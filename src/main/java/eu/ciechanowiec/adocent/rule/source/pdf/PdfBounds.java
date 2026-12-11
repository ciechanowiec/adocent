package eu.ciechanowiec.adocent.rule.source.pdf;

/**
 * The edges of a word in page coordinates.
 *
 * @param left   the left edge
 * @param top    the top edge
 * @param right  the right edge
 * @param bottom the bottom edge
 */
record PdfBounds(double left, double top, double right, double bottom) {

    double height() {
        return this.bottom() - this.top();
    }
}
