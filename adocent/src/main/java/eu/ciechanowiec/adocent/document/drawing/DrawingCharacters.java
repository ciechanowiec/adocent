package eu.ciechanowiec.adocent.document.drawing;

import java.util.List;

/**
 * Label regions that can carry Polish letters while the drawing strokes remain ASCII.
 *
 * @param rows        the original source rows
 * @param boxes       the recognized outlines
 * @param annotations the source rows with recognized connector labels masked
 */
public record DrawingCharacters(List<String> rows, List<DrawingBox> boxes, List<String> annotations) {

    private static final String POLISH = "ąćęłńóśźżĄĆĘŁŃÓŚŹŻ";

    /**
     * Keeps the source reading immutable.
     */
    public DrawingCharacters {
        rows = List.copyOf(rows);
        boxes = List.copyOf(boxes);
        annotations = List.copyOf(annotations);
    }

    /**
     * Reads label regions through the same outlines and annotations as diagram recognition.
     *
     * @param rows the original drawing
     */
    public DrawingCharacters(List<String> rows) {
        this(rows, DrawingBox.in(new DrawingGrid(rows)));
    }

    private DrawingCharacters(List<String> rows, List<DrawingBox> boxes) {
        this(rows, boxes, new DrawingLabels(rows, boxes).masked());
    }

    /**
     * Says whether a non-ASCII code point is a permitted Polish label character.
     *
     * @param row    the original row
     * @param column the code-point column
     * @return whether the character and its label ownership are permitted
     */
    public boolean polishLabel(int row, int column) {
        String text = this.rows().get(row);
        int point = text.codePointAt(text.offsetByCodePoints(0, column));
        return POLISH.indexOf(point) >= 0 && this.label(row, column);
    }

    private boolean label(int row, int column) {
        boolean inside = this.boxes().stream().anyMatch(
            box -> box.inside(row, column)
        );
        String masked = this.annotations().get(row);
        boolean annotation = masked.codePointAt(masked.offsetByCodePoints(0, column)) == ' ';
        boolean participant = row == 0 && DrawingShape.sequence(new DrawingGrid(this.rows()).rows());
        return inside || annotation || participant;
    }
}
