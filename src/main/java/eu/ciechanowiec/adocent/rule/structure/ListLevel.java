package eu.ciechanowiec.adocent.rule.structure;

/**
 * One open list level, counted as the document writes its items.
 *
 * <p>A level is identified by the marker its items are written with, because that is what the
 * renderer groups them by: two items carrying the same marker belong to the same level, and an item
 * carrying a marker no open level uses opens a level nested inside the one above it. The first item
 * is remembered so that a level closing with one item can be reported where its numbering began.
 *
 * @param marker the marker every item of the level is written with
 * @param items  how many items the level has been given so far
 * @param first  the line the first item of the level was written on
 */
record ListLevel(String marker, int items, StructureLine first) {

    private static final int ONE = 1;

    /**
     * Opens a level on its first item.
     *
     * @param marker the marker every item of the level is written with
     * @param first  the line the first item was written on
     * @return the level, holding that one item
     */
    static ListLevel opened(String marker, StructureLine first) {
        return new ListLevel(marker, ONE, first);
    }

    /**
     * Gives the same level with one more item counted.
     *
     * @return the level, one item longer
     */
    ListLevel more() {
        return new ListLevel(this.marker(), this.items() + ONE, this.first());
    }

    /**
     * Says whether the level closed with a single item.
     *
     * @return whether exactly one item was written at the level
     */
    boolean lone() {
        return this.items() == ONE;
    }
}
