package eu.ciechanowiec.adocent.document.drawing;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * A topology view used only to recognise a drawing, leaving its original characters untouched.
 *
 * @param rows source rows normalised to one character per original code point
 */
record DrawingGrid(List<String> rows) {

    private static final Map<Integer, Integer> LINES = Map.of(
        0x2500, (int) '-', 0x2501, (int) '-', 0x2550, (int) '-',
        0x2502, (int) '|', 0x2503, (int) '|', 0x2551, (int) '|',
        0x2190, (int) '<', 0x2192, (int) '>', 0x2191, (int) '^', 0x2193, (int) 'v'
    );

    private static final int FIRST_CORNER = 0x250C;

    private static final int LAST_CORNER = 0x254B;

    private static final int FIRST_DOUBLE = 0x2552;

    private static final int LAST_DOUBLE = 0x256C;

    private static final int ASCII_LIMIT = 128;

    DrawingGrid {
        rows = rows.stream().map(DrawingGrid::normalised).toList();
    }

    int at(int row, int column) {
        String line = this.rows().get(row);
        return column >= line.length() ? ' ' : line.charAt(column);
    }

    boolean is(int row, int column, String allowed) {
        return allowed.indexOf(this.at(row, column)) >= 0;
    }

    boolean contained(List<DrawingBox> boxes) {
        return IntStream.range(0, this.rows().size()).allMatch(
            row -> IntStream.range(0, this.rows().get(row).length()).allMatch(
                column -> this.stroke(row, column)
                    || boxes.stream().anyMatch(box -> box.contains(row, column))
            )
        );
    }

    private boolean stroke(int row, int column) {
        return Character.isWhitespace(this.at(row, column)) || this.is(row, column, "+-|^v<>");
    }

    private static String normalised(String line) {
        StringBuilder result = new StringBuilder();
        line.codePoints().map(DrawingGrid::point).forEach(result::appendCodePoint);
        return result.toString();
    }

    private static int point(int value) {
        return LINES.getOrDefault(value, junction(value) ? '+' : ordinary(value));
    }

    private static boolean junction(int value) {
        boolean corner = value >= FIRST_CORNER && value <= LAST_CORNER;
        boolean doubled = value >= FIRST_DOUBLE && value <= LAST_DOUBLE;
        return corner || doubled;
    }

    private static int ordinary(int value) {
        if (value < ASCII_LIMIT) {
            return value;
        }
        boolean space = Character.isWhitespace(value) || Character.isSpaceChar(value);
        return space ? ' ' : 'a';
    }
}
