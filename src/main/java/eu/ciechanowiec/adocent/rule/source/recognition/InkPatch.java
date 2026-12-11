package eu.ciechanowiec.adocent.rule.source.recognition;

import java.util.ArrayDeque;
import java.util.Deque;
import lombok.experimental.UtilityClass;

/**
 * One connected patch of ink on a map, grown from one of its pixels.
 *
 * <p>Two ink pixels belong to one patch when they touch along a side or at a corner. The patch is
 * grown by walking from the first pixel to every pixel that touches one already reached, and what
 * is kept of it is the box that spans it.
 */
@UtilityClass
final class InkPatch {

    private static final int[][] NEIGHBOURS = {
        {-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}
    };

    /**
     * Grows the patch one pixel belongs to and marks every pixel of it as seen.
     *
     * @param start   the position of the first pixel
     * @param ink     which pixels hold ink
     * @param seen    which pixels were already reached, extended by the patch
     * @param columns how many pixels one row of the map holds
     * @return the box spanning the patch
     */
    static TextBox grown(int start, boolean[] ink, boolean[] seen, int columns) {
        Deque<Integer> pending = new ArrayDeque<>();
        pending.push(start);
        seen[start] = true;
        int left = start % columns;
        int right = left;
        int top = start / columns;
        int bottom = top;
        while (!pending.isEmpty()) {
            int at = pending.pop();
            left = Math.min(left, at % columns);
            right = Math.max(right, at % columns);
            top = Math.min(top, at / columns);
            bottom = Math.max(bottom, at / columns);
            reached(at, ink, seen, columns).forEach(pending::push);
        }
        return new TextBox(left, top, right, bottom);
    }

    private static Deque<Integer> reached(int at, boolean[] ink, boolean[] seen, int columns) {
        Deque<Integer> next = new ArrayDeque<>();
        int rows = ink.length / columns;
        for (int[] offset : NEIGHBOURS) {
            int nearRow = at / columns + offset[0];
            int nearColumn = at % columns + offset[1];
            int near = nearRow * columns + nearColumn;
            if (within(nearRow, nearColumn, rows, columns) && ink[near] && !seen[near]) {
                seen[near] = true;
                next.push(near);
            }
        }
        return next;
    }

    private static boolean within(int row, int column, int rows, int columns) {
        boolean rowInside = row >= 0 && row < rows;
        boolean columnInside = column >= 0 && column < columns;
        return rowInside && columnInside;
    }
}
