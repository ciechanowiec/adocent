package eu.ciechanowiec.adocent.rule.source.recognition;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A stretch of rows with one gutter running down through all of them.
 *
 * <p>The stretch is a table when wording stands on both sides of the gutter. The numbers of a numbered list
 * stand in a column of their own too, but they are no wording, so a list isn't taken for a table.
 *
 * @param rows   the rows, from the first to the last one that leaves the gutter blank
 * @param gutter the gutter
 */
record ScannedTable(List<List<ReadLine>> rows, Gutter gutter) {

    private static final Pattern WORDING = Pattern.compile("\\p{L}{3}");

    private static final int LEAST_ROWS = 2;

    ScannedTable {
        rows = List.copyOf(rows);
    }

    boolean divided() {
        return this.shared() >= LEAST_ROWS && worded(this.side(true)) && worded(this.side(false));
    }

    /**
     * Counts the rows with a line on both sides of the gutter.
     *
     * @return the number of such rows
     */
    long shared() {
        return this.rows().stream()
            .filter(row -> row.stream().map(this.gutter()::before).distinct().count() > 1)
            .count();
    }

    /**
     * Gives the rows of the left side and then those of the right side, each read column by column in turn.
     *
     * @return every line of the table, in that order
     */
    List<List<ReadLine>> columns() {
        return Stream.of(true, false)
            .flatMap(before -> new ColumnOrder(this.side(before)).ordered().stream())
            .toList();
    }

    private List<List<ReadLine>> side(boolean before) {
        return this.rows().stream()
            .map(row -> row.stream().filter(line -> this.gutter().before(line) == before).toList())
            .filter(row -> !row.isEmpty())
            .toList();
    }

    private static boolean worded(List<List<ReadLine>> side) {
        return side.stream()
            .filter(row -> row.stream().anyMatch(line -> WORDING.matcher(line.text()).find()))
            .count() >= LEAST_ROWS;
    }
}
