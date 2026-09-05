package eu.ciechanowiec.adocent.report;

import java.util.stream.Stream;

/**
 * One column of a report, as wide as the widest thing written in it.
 *
 * <p>The width is read from the entries rather than fixed, so a document of a thousand lines and a
 * document of ten are each written as narrow as they can be. What the column answers with is the
 * filler that follows an entry rather than the padded entry itself, because an entry is written with
 * color and a color reaches a reader as characters that take up no width.
 *
 * @param width how wide the column is, the gap that separates it from the next one included
 */
record Column(int width) {

    private static final int GAP = 2;

    private static final String SPACE = " ";

    /**
     * Measures a column against everything written in it.
     *
     * @param entries what the column holds
     * @return the column as wide as the widest entry
     */
    static Column of(Stream<String> entries) {
        return new Column(entries.mapToInt(String::length).max().orElse(0) + GAP);
    }

    /**
     * Measures a column against one thing, which is the widest it will hold.
     *
     * @param entry the widest thing the column holds
     * @return the column as wide as that entry
     */
    static Column of(String entry) {
        return new Column(entry.length() + GAP);
    }

    /**
     * Gives what follows an entry so that the next column starts where it should.
     *
     * @param entry what was written in the column
     * @return the spaces separating the entry from the next column
     */
    String filler(String entry) {
        return SPACE.repeat(Math.max(0, this.width() - entry.length()));
    }

    /**
     * Gives what stands in the place of the column on a line that skips it.
     *
     * @return the spaces the whole column takes up
     */
    String skipped() {
        return SPACE.repeat(this.width());
    }
}
