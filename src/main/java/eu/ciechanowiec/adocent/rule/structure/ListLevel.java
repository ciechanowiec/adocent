package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.DocumentElement;
import java.util.Collection;
import java.util.Deque;

/**
 * One open list level, counted as the document writes its items.
 *
 * <p>A level is identified by the marker its items are written with, because that is what the
 * renderer groups them by: two items carrying the same marker belong to the same level, and an item
 * carrying a marker no open level uses opens a level nested inside the one above it. The first item
 * is remembered so that a level closing with one item can be reported where its numbering began.
 *
 * <p>The levels open at one point of a walk are counted here rather than by the walk itself, because
 * a list is written in two places a rule reads differently: the lines of the document, where a level
 * is opened by the marker written on a line, and the cells of a table, where the parse has already
 * separated the lists of one cell from those of the cell beside it. What an item does to the levels
 * open above it is the same in both, so both ask for it here.
 *
 * @param marker the marker every item of the level is written with
 * @param items  how many items the level has been given so far
 * @param first  the first item of the level, as the place a finding about the level is stated at
 */
record ListLevel(String marker, int items, DocumentElement first) {

    private static final int ONE = 1;

    /**
     * Opens a level on its first item.
     *
     * @param marker the marker every item of the level is written with
     * @param first  the first item of the level, as the place a finding about it is stated at
     * @return the level, holding that one item
     */
    static ListLevel opened(String marker, DocumentElement first) {
        return new ListLevel(marker, ONE, first);
    }

    /**
     * Counts one item into the levels open above it.
     *
     * <p>An item carrying the marker of an open level belongs to that level, so every level opened
     * inside that one closes with the item. An item carrying a marker no open level uses opens a
     * level of its own, nested inside the levels already open.
     *
     * @param open   the levels open at this point of the walk, the innermost of them first
     * @param lone   where a level closing with a single item is gathered
     * @param marker the marker the item is written with
     * @param first  the item itself, as the place a finding about the level it opens is stated at
     */
    static void counted(
        Deque<ListLevel> open, Collection<ListLevel> lone, String marker, DocumentElement first
    ) {
        if (open.stream().anyMatch(level -> level.marker().equals(marker))) {
            closed(open, lone, deeper(open, marker));
            open.push(open.pop().more());
        } else {
            open.push(opened(marker, first));
        }
    }

    /**
     * Closes the innermost levels of a walk.
     *
     * @param open   the levels open at this point of the walk, the innermost of them first
     * @param lone   where a level closing with a single item is gathered
     * @param levels how many of the open levels close here
     */
    static void closed(Deque<ListLevel> open, Collection<ListLevel> lone, int levels) {
        for (int closing = 0; closing < levels; closing += 1) {
            ListLevel level = open.pop();
            if (level.lone()) {
                lone.add(level);
            }
        }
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

    private static int deeper(Collection<ListLevel> open, String marker) {
        return (int) open.stream().takeWhile(level -> !level.marker().equals(marker)).count();
    }
}
