package eu.ciechanowiec.adocent.document.drawing;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Ordinary connector annotations adjacent to an uninterrupted arrow shaft.
 *
 * <p>Only the annotation is masked. Source code surrounding a drawing still prevents recognition,
 * and letters in a label cannot become arrowheads when the geometry rules read the same drawing.
 *
 * @param lines the original drawing rows
 * @param boxes the outlines whose interiors already own their labels
 */
record DrawingLabels(List<String> lines, List<DrawingBox> boxes) {

    private static final Pattern WORDS = Pattern.compile("[A-Za-z0-9]+(?:[ /-][A-Za-z0-9]+)*");

    private static final Pattern STROKES = Pattern.compile("[- v]+");

    DrawingLabels {
        lines = List.copyOf(lines);
        boxes = List.copyOf(boxes);
    }

    List<String> masked() {
        DrawingGrid grid = new DrawingGrid(this.lines());
        List<DrawingBox> walled = this.boxes().stream().filter(box -> box.walled(grid)).toList();
        List<String> outside = DrawingArrow.masked(grid.rows(), walled);
        List<DrawingArrow> arrows = DrawingArrow.paths(grid.rows(), walled);
        return IntStream.range(0, this.lines().size()).mapToObj(
            row -> mask(
                this.lines().get(row), WORDS.matcher(outside.get(row)).results()
                    .filter(label -> !STROKES.matcher(label.group()).matches())
                    .filter(label -> arrows.stream().anyMatch(arrow -> beside(grid, row, label, arrow)))
                    .toList()
            )
        ).toList();
    }

    private static boolean beside(DrawingGrid grid, int row, MatchResult label, DrawingArrow arrow) {
        if (arrow.horizontal()) {
            return Math.abs(row - arrow.start().row()) == 1
                && label.start() >= arrow.start().column() && label.end() <= arrow.end().column() + 1;
        }
        return vertical(grid, row, label, arrow);
    }

    private static boolean vertical(DrawingGrid grid, int row, MatchResult label, DrawingArrow arrow) {
        int column = arrow.start().column();
        boolean alongside = row >= arrow.start().row() && row <= arrow.end().row()
            && grid.is(row, column, "|");
        int first = Math.min(column + 1, label.end());
        int last = Math.max(column, label.start());
        return alongside && first < last
            && IntStream.range(first, last).allMatch(index -> Character.isWhitespace(grid.at(row, index)));
    }

    private static String mask(String line, List<MatchResult> labels) {
        List<Integer> points = line.codePoints().boxed().toList();
        StringBuilder masked = new StringBuilder();
        IntStream.range(0, points.size()).forEach(
            column -> masked.appendCodePoint(
                labels.stream().anyMatch(label -> column >= label.start() && column < label.end())
                    ? ' ' : points.get(column)
            )
        );
        return masked.toString();
    }
}
