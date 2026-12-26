package eu.ciechanowiec.adocent.rule.source.recognition;

import eu.ciechanowiec.adocent.model.Tensor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The lines of text the detector found, read out of the map it answered with.
 *
 * <p>The detector answers with a map that says, for every pixel it read, how surely the pixel lies
 * on text. The map is cut at a threshold into ink and paper, the ink is thickened by one pixel so
 * that letters of one line touch, and every connected patch of ink is one candidate line. A patch
 * too small to hold a letter is passed over, and so is one whose pixels the detector was unsure
 * about. The rest are widened by a margin in proportion to their area, because the detector marks
 * the core of a line rather than its full extent, and placed back on the picture.
 *
 * @param map   what the detector answered with, one plane of one picture
 * @param input what the detector read
 */
record DetectedBoxes(Tensor map, DetectorInput input) {

    private static final float THRESHOLD = 0.3F;

    private static final float LEAST_SCORE = 0.5F;

    private static final double MARGIN_RATIO = 1.6;

    private static final int LEAST_SIDE = 3;

    private static final int LEAST_WIDENED_SIDE = 5;

    private static final int MOST = 1000;

    private static final int ROWS_AXIS = 2;

    private static final int COLUMNS_AXIS = 3;

    private static final int HALF_PERIMETER = 2;

    /**
     * Reads the lines out of the map.
     *
     * @return the lines, in the order their first ink pixel lies in the map
     */
    List<TextBox> found() {
        int rows = Math.toIntExact(this.map().extent(ROWS_AXIS));
        int columns = Math.toIntExact(this.map().extent(COLUMNS_AXIS));
        return patches(dilated(this.binarized(), columns), columns).stream()
            .map(patch -> this.kept(patch, rows, columns))
            .flatMap(Optional::stream)
            .limit(MOST)
            .toList();
    }

    private static List<TextBox> patches(boolean[] ink, int columns) {
        boolean[] seen = new boolean[ink.length];
        List<TextBox> patches = new ArrayList<>();
        for (int at = 0; at < ink.length; at += 1) {
            if (ink[at] && !seen[at]) {
                patches.add(InkPatch.grown(at, ink, seen, columns));
            }
        }
        return patches;
    }

    private boolean[] binarized() {
        boolean[] ink = new boolean[Math.toIntExact(this.map().extent(ROWS_AXIS) * this.map().extent(COLUMNS_AXIS))];
        for (int at = 0; at < ink.length; at += 1) {
            ink[at] = this.map().at(at) > THRESHOLD;
        }
        return ink;
    }

    /*
     * Every pixel takes the ink of itself and of its neighbours above and to the left, which is the
     * one-pixel thickening the models were proven with.
     */
    private static boolean[] dilated(boolean[] ink, int columns) {
        boolean[] thick = new boolean[ink.length];
        for (int at = 0; at < ink.length; at += 1) {
            thick[at] = ink[at] || nearInked(ink, columns, at);
        }
        return thick;
    }

    private static boolean nearInked(boolean[] ink, int columns, int at) {
        return inked(ink, columns, at, -1) || inked(ink, columns, at, -columns) || inked(
            ink, columns, at, -columns - 1
        );
    }

    /*
     * Whether the pixel at an offset holds ink, where an offset that leaves the map or wraps around
     * a row edge names no pixel at all.
     */
    private static boolean inked(boolean[] ink, int columns, int at, int offset) {
        int near = at + offset;
        boolean adjacent = Math.abs(near % columns - at % columns) <= 1;
        return near >= 0 && adjacent && ink[near];
    }

    private Optional<TextBox> kept(TextBox patch, int rows, int columns) {
        if (patch.shorterSide() < LEAST_SIDE || this.score(patch, columns) < LEAST_SCORE) {
            return Optional.empty();
        }
        double margin = patch.width() * patch.height() * MARGIN_RATIO
            / (HALF_PERIMETER * (patch.width() + patch.height()));
        TextBox widened = new TextBox(
            Math.toIntExact(Math.max(0, Math.round(patch.left() - margin))),
            Math.toIntExact(Math.max(0, Math.round(patch.top() - margin))),
            Math.toIntExact(Math.min(columns - 1, Math.round(patch.right() + margin))),
            Math.toIntExact(Math.min(rows - 1, Math.round(patch.bottom() + margin)))
        );
        return widened.shorterSide() < LEAST_WIDENED_SIDE
            ? Optional.empty()
            : Optional.of(this.placed(widened));
    }

    private float score(TextBox patch, int columns) {
        float sum = 0;
        for (int at = 0; at < patch.width() * patch.height(); at += 1) {
            int row = patch.top() + at / patch.width();
            int column = patch.left() + at % patch.width();
            sum += this.map().at(row * columns + column);
        }
        return sum / (patch.width() * patch.height());
    }

    private TextBox placed(TextBox widened) {
        double across = this.input().stretchAcross();
        double down = this.input().stretchDown();
        int width = this.input().picture().width();
        int height = this.input().picture().height();
        return new TextBox(
            Math.clamp(Math.round(widened.left() * across), 0, width - 1),
            Math.clamp(Math.round(widened.top() * down), 0, height - 1),
            Math.clamp(Math.round(widened.right() * across), 0, width - 1),
            Math.clamp(Math.round(widened.bottom() * down), 0, height - 1)
        );
    }
}
