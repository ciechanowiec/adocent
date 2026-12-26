package eu.ciechanowiec.adocent.rule.source.recognition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The lines of a picture in the order a reader reads them: row by row, and left to right in a row.
 *
 * <p>Two boxes lie in one row when they overlap each other along the height of the picture by at
 * least half of the lower one, which is how the words of one sentence set in separate boxes, a tall
 * capital that starts a line, and the columns of a table come out side by side rather than one
 * under the other. Two boxes of one row that overlap each other along the width are one box, because
 * the detector widens every box by a margin, and a word cut in two by the detector would otherwise be
 * read twice, once at the end of one box and once at the start of the next.
 *
 * @param boxes the lines, in any order
 */
record LineOrder(List<TextBox> boxes) {

    private static final double LEAST_OVERLAP = 0.5;

    LineOrder {
        boxes = List.copyOf(boxes);
    }

    /**
     * Orders the lines into rows.
     *
     * @return the rows top to bottom, each holding its boxes left to right
     */
    List<List<TextBox>> rows() {
        List<List<TextBox>> rows = new ArrayList<>();
        for (TextBox box : this.boxes().stream().sorted(Comparator.comparingInt(TextBox::top)).toList()) {
            if (rows.isEmpty() || !sameRow(rows.getLast().getFirst(), box)) {
                rows.add(new ArrayList<>());
            }
            rows.getLast().add(box);
        }
        return rows.stream()
            .map(row -> merged(row.stream().sorted(Comparator.comparingInt(TextBox::left)).toList()))
            .toList();
    }

    private static List<TextBox> merged(List<TextBox> row) {
        List<TextBox> joined = new ArrayList<>();
        for (TextBox box : row) {
            appended(joined, box);
        }
        return List.copyOf(joined);
    }

    private static void appended(List<TextBox> joined, TextBox box) {
        if (joined.isEmpty() || box.left() > joined.getLast().right()) {
            joined.add(box);
        } else {
            TextBox last = joined.removeLast();
            joined.add(
                new TextBox(
                    last.left(),
                    Math.min(last.top(), box.top()),
                    Math.max(last.right(), box.right()),
                    Math.max(last.bottom(), box.bottom())
                )
            );
        }
    }

    private static boolean sameRow(TextBox reference, TextBox box) {
        int overlap = Math.min(reference.bottom(), box.bottom()) - Math.max(reference.top(), box.top()) + 1;
        return overlap >= LEAST_OVERLAP * Math.min(reference.height(), box.height());
    }
}
