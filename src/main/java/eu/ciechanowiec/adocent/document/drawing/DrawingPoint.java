package eu.ciechanowiec.adocent.document.drawing;

/**
 * One position in the original drawing's code-point grid.
 *
 * @param row    the zero-based row
 * @param column the zero-based column
 */
public record DrawingPoint(int row, int column) {

    /**
     * Tests whether a rectangle owns this position.
     *
     * @param box the rectangle to inspect
     * @return whether the position is inside or on its border
     */
    public boolean inside(DrawingBox box) {
        return box.contains(this.row(), this.column());
    }
}
