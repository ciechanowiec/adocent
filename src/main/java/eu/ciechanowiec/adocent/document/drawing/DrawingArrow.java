package eu.ciechanowiec.adocent.document.drawing;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * An uninterrupted ASCII arrow shaft outside rectangular outlines.
 *
 * @param start      the first position, from top to bottom or left to right
 * @param end        the last position in the same ordering
 * @param horizontal whether the shaft runs across columns
 */
public record DrawingArrow(DrawingPoint start, DrawingPoint end, boolean horizontal) {

    private static final int ASCII_LIMIT = 128;

    private static final Pattern HORIZONTAL = Pattern.compile("[<>-]+");

    private static final Pattern VERTICAL = Pattern.compile("[|^v]+");

    private static final Pattern HORIZONTAL_ARROW = Pattern.compile("<?-+>?");

    private static final Pattern VERTICAL_ARROW = Pattern.compile("\\^?\\|*v?");

    /**
     * Reads straight arrow runs while keeping box labels and borders out of the shaft.
     *
     * @param lines the original drawing rows
     * @return the supported runs, including runs with a missing endpoint
     */
    public static List<DrawingArrow> in(List<String> lines) {
        List<DrawingBox> boxes = DrawingBox.of(lines);
        return paths(new DrawingLabels(lines, boxes).masked(), boxes);
    }

    static List<DrawingArrow> paths(List<String> lines, List<DrawingBox> boxes) {
        List<String> masked = masked(lines, boxes);
        int width = masked.stream().mapToInt(String::length).max().orElse(0);
        Stream<DrawingArrow> horizontal = IntStream.range(0, masked.size()).boxed().flatMap(
            row -> HORIZONTAL.matcher(masked.get(row)).results().filter(DrawingArrow::horizontal)
                .map(
                    match -> new DrawingArrow(
                        new DrawingPoint(row, match.start()),
                        new DrawingPoint(row, match.end() - 1), true
                    )
                )
        );
        Stream<DrawingArrow> vertical = IntStream.range(0, width).boxed().flatMap(
            column -> VERTICAL.matcher(column(masked, column)).results().filter(DrawingArrow::vertical)
                .map(
                    match -> new DrawingArrow(
                        new DrawingPoint(match.start(), column),
                        new DrawingPoint(match.end() - 1, column), false
                    )
                )
        );
        return Stream.concat(horizontal, vertical).toList();
    }

    /**
     * Gives the position immediately before the shaft.
     *
     * @return its source-side or destination-side attachment position
     */
    public DrawingPoint before() {
        return this.horizontal() ? new DrawingPoint(this.start().row(), this.start().column() - 1)
            : new DrawingPoint(this.start().row() - 1, this.start().column());
    }

    /**
     * Gives the position immediately after the shaft.
     *
     * @return its other attachment position
     */
    public DrawingPoint after() {
        return this.horizontal() ? new DrawingPoint(this.end().row(), this.end().column() + 1)
            : new DrawingPoint(this.end().row() + 1, this.end().column());
    }

    static List<String> masked(List<String> lines, List<DrawingBox> boxes) {
        return IntStream.range(0, lines.size()).mapToObj(
            row -> mask(lines.get(row), boxes, row)
        ).toList();
    }

    private static String mask(String line, List<DrawingBox> boxes, int row) {
        List<Integer> points = line.codePoints().boxed().toList();
        StringBuilder masked = new StringBuilder();
        IntStream.range(0, points.size()).forEach(
            column -> masked.appendCodePoint(
                boxes.stream().anyMatch(box -> box.contains(row, column))
                    ? ' ' : ascii(points.get(column))
            )
        );
        return masked.toString();
    }

    private static int ascii(int point) {
        return point < ASCII_LIMIT ? point : ' ';
    }

    private static String column(List<String> rows, int column) {
        StringBuilder text = new StringBuilder();
        rows.forEach(row -> text.append(column < row.length() ? row.charAt(column) : ' '));
        return text.toString();
    }

    private static boolean horizontal(MatchResult match) {
        String text = match.group();
        return HORIZONTAL_ARROW.matcher(text).matches() && (text.indexOf('<') >= 0 || text.indexOf('>') >= 0);
    }

    private static boolean vertical(MatchResult match) {
        String text = match.group();
        return VERTICAL_ARROW.matcher(text).matches() && (text.indexOf('^') >= 0 || text.indexOf('v') >= 0);
    }
}
