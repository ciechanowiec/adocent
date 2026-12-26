package eu.ciechanowiec.adocent.document.drawing;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Finite drawing identity from connected outlines, an explicit title, or a named pipe-and-arrow sequence.
 *
 * @param lines original native block content
 * @param title the title actually attached to this block by the parser
 */
public record DrawingShape(List<String> lines, Optional<String> title) {

    private static final Pattern PARTICIPANTS = Pattern.compile(
        "[ \\t]*[A-Za-z][A-Za-z0-9_-]*"
            + "(?:[ \\t]{2,}[A-Za-z][A-Za-z0-9_-]*)+[ \\t]*"
    );

    private static final Pattern SEQUENCE_ROW = Pattern.compile("[ \\t|<>-]+");

    private static final Pattern MESSAGE = Pattern.compile("\\|(?:<?-+>|<-+>?)\\|");

    public DrawingShape {
        lines = List.copyOf(lines);
    }

    /**
     * Tells whether the lines draw a diagram: outlines that connect, a title that declares one, or a
     * pipe-and-arrow sequence.
     *
     * @return whether the lines are a drawing
     */
    public boolean recognised() {
        DrawingGrid grid = new DrawingGrid(this.lines());
        boolean declared = this.title().flatMap(value -> new DrawingTitle(value).prefix()).isPresent();
        List<DrawingBox> boxes = DrawingBox.in(grid).stream().filter(box -> declared || box.walled(grid)).toList();
        if (boxes.isEmpty() || !this.annotated(boxes).contained(boxes)) {
            return sequence(grid.rows());
        }
        return declared || connected(grid, boxes) || attached(this.lines(), boxes) || sequence(grid.rows());
    }

    private DrawingGrid annotated(List<DrawingBox> boxes) {
        return new DrawingGrid(new DrawingLabels(this.lines(), boxes).masked());
    }

    private static boolean connected(DrawingGrid grid, List<DrawingBox> boxes) {
        return boxes.stream().anyMatch(first -> boxes.stream().anyMatch(other -> first.connected(grid, other)));
    }

    private static boolean attached(List<String> lines, List<DrawingBox> boxes) {
        return DrawingArrow.in(lines).stream().anyMatch(
            arrow -> boxes.stream().anyMatch(
                box -> arrow.before().inside(box) || arrow.after().inside(box)
            )
        );
    }

    static boolean sequence(List<String> rows) {
        if (rows.size() < 3 || !PARTICIPANTS.matcher(rows.getFirst()).matches()) {
            return false;
        }
        List<String> body = rows.subList(1, rows.size());
        boolean strokes = body.stream().allMatch(row -> SEQUENCE_ROW.matcher(row).matches());
        boolean lifelines = body.stream().filter(row -> row.chars().filter(point -> point == '|').count() >= 2)
            .count() >= 2;
        return strokes && lifelines && body.stream().anyMatch(row -> MESSAGE.matcher(row).find());
    }
}
