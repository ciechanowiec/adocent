package eu.ciechanowiec.adocent.rule.source.recognition;

/**
 * The place of one line of text on a picture, as the pixels it spans.
 *
 * @param left   the first column
 * @param top    the first row
 * @param right  the last column
 * @param bottom the last row
 */
record TextBox(int left, int top, int right, int bottom) {

    int width() {
        return this.right() - this.left() + 1;
    }

    int height() {
        return this.bottom() - this.top() + 1;
    }

    int shorterSide() {
        return Math.min(this.width(), this.height());
    }
}
