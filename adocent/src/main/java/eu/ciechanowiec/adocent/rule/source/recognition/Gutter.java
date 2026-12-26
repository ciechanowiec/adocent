package eu.ciechanowiec.adocent.rule.source.recognition;

import java.util.List;

/**
 * The blank band between two columns of a table, as the pixels between its edges.
 *
 * @param left  the last column of pixels the lines left of the gutter reach
 * @param right the first column of pixels the lines right of the gutter reach
 */
record Gutter(int left, int right) {

    /**
     * Gives the gutter between two lines beside each other.
     *
     * @param before the line on the left
     * @param after  the line on the right
     * @return the blank band from the end of the one to the start of the other
     */
    static Gutter between(ReadLine before, ReadLine after) {
        int end = before.box().right();
        int start = after.box().left();
        return new Gutter(end, start);
    }

    /**
     * Narrows the gutter to what one more row leaves blank.
     *
     * @param row the lines of the row
     * @return the gutter between the lines on either side of it, closed when a line crosses it
     */
    Gutter narrowed(List<ReadLine> row) {
        int reached = row.stream().filter(this::before).mapToInt(line -> line.box().right()).max().orElse(this.left());
        int opened = row.stream().filter(line -> !this.before(line)).mapToInt(line -> line.box().left()).min()
            .orElse(this.right());
        return new Gutter(Math.max(this.left(), reached), Math.min(this.right(), opened));
    }

    boolean open() {
        return this.left() < this.right();
    }

    /**
     * Says on which side of the gutter a line stands.
     *
     * @param line the line to place
     * @return whether the middle of the line lies left of the middle of the gutter
     */
    boolean before(ReadLine line) {
        return line.box().left() + line.box().right() < this.left() + this.right();
    }
}
