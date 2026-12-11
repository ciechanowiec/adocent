package eu.ciechanowiec.adocent.document.drawing;

import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * A rectangular outline that can still be recognised when an interior side wall is missing.
 *
 * @param top    top border row
 * @param bottom bottom border row
 * @param left   left border column
 * @param right  right border column
 */
public record DrawingBox(int top, int bottom, int left, int right) {

    private static final Pattern BORDER = Pattern.compile("\\+[-+]+\\+");

    /**
     * Reads the matching border intervals of an already assessed drawing.
     *
     * @param lines the original drawing rows
     * @return the rectangular outlines
     */
    public static List<DrawingBox> of(List<String> lines) {
        DrawingGrid grid = new DrawingGrid(lines);
        return in(grid, false).stream().filter(box -> box.walled(grid)).toList();
    }

    static List<DrawingBox> in(DrawingGrid grid) {
        return in(grid, true);
    }

    private static List<DrawingBox> in(DrawingGrid grid, boolean tolerant) {
        return IntStream.range(0, grid.rows().size()).boxed().flatMap(
            row -> BORDER.matcher(grid.rows().get(row)).results()
                .flatMap(border -> below(grid, row, border, tolerant).stream())
        ).toList();
    }

    private static boolean sided(DrawingGrid grid, int row, MatchResult border) {
        return grid.is(row, border.start(), "|") || grid.is(row, border.end() - 1, "|");
    }

    private static Optional<DrawingBox> below(DrawingGrid grid, int row, MatchResult border, boolean tolerant) {
        boolean shifted = tolerant && row + 1 < grid.rows().size() && sided(grid, row + 1, border);
        return IntStream.range(row + 2, grid.rows().size())
            .boxed().flatMap(
                next -> BORDER.matcher(grid.rows().get(next)).results()
                    .filter(other -> matching(other, border, shifted))
                    .map(_ -> new DrawingBox(row, next, border.start(), border.end() - 1))
            ).findFirst();
    }

    private static boolean matching(MatchResult other, MatchResult border, boolean shifted) {
        boolean displaced = shifted && Math.abs(other.start() - border.start()) == 1;
        return other.group().length() == border.group().length()
            && (other.start() == border.start() || displaced);
    }

    /**
     * Tests a position against the outline, including its border.
     *
     * @param row    the row to inspect
     * @param column the column to inspect
     * @return whether the position belongs to the rectangle
     */
    public boolean contains(int row, int column) {
        return row >= this.top() && row <= this.bottom() && this.across(column);
    }

    boolean inside(int row, int column) {
        boolean vertical = row > this.top() && row < this.bottom();
        boolean horizontal = column > this.left() && column < this.right();
        return vertical && horizontal;
    }

    boolean walled(DrawingGrid grid) {
        return IntStream.range(this.top() + 1, this.bottom())
            .anyMatch(row -> grid.is(row, this.left(), "|") || grid.is(row, this.right(), "|"));
    }

    private boolean across(int column) {
        return column >= this.left() && column <= this.right();
    }

    /**
     * Tests whether the interior carries any non-whitespace label character.
     *
     * @param lines the original drawing rows
     * @return whether the interior is nonempty, without judging the label's meaning
     */
    public boolean labelled(List<String> lines) {
        DrawingGrid grid = new DrawingGrid(lines);
        return IntStream.range(this.top() + 1, this.bottom()).anyMatch(
            row -> IntStream.range(this.left() + 1, this.right())
                .anyMatch(column -> !Character.isWhitespace(grid.at(row, column)))
        );
    }

    boolean connected(DrawingGrid grid, DrawingBox other) {
        return this.horizontal(grid, other) || this.vertical(grid, other);
    }

    private boolean horizontal(DrawingGrid grid, DrawingBox other) {
        return other.left() > this.right() + 1
            && IntStream.range(Math.max(this.top(), other.top()), Math.min(this.bottom(), other.bottom()) + 1)
                .anyMatch(row -> this.horizontalAt(grid, other, row));
    }

    private boolean horizontalAt(DrawingGrid grid, DrawingBox other, int row) {
        boolean endpoints = grid.is(row, this.right(), "+|") && grid.is(row, other.left(), "+|");
        return endpoints
            && IntStream.range(this.right() + 1, other.left()).allMatch(column -> grid.is(row, column, "-+<>"))
            && IntStream.range(this.right() + 1, other.left()).anyMatch(column -> grid.is(row, column, "<>"));
    }

    private boolean vertical(DrawingGrid grid, DrawingBox other) {
        return other.top() > this.bottom() + 1
            && IntStream.rangeClosed(Math.max(this.left(), other.left()), Math.min(this.right(), other.right()))
                .anyMatch(column -> this.verticalAt(grid, other, column));
    }

    private boolean verticalAt(DrawingGrid grid, DrawingBox other, int column) {
        boolean endpoints = grid.is(this.bottom(), column, "+-") && grid.is(other.top(), column, "+-");
        return endpoints
            && IntStream.range(this.bottom() + 1, other.top()).allMatch(row -> grid.is(row, column, "|+^v"))
            && IntStream.range(this.bottom() + 1, other.top()).anyMatch(row -> grid.is(row, column, "^v"));
    }
}
