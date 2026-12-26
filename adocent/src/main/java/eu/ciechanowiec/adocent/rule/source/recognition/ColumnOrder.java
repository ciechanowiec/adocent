package eu.ciechanowiec.adocent.rule.source.recognition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * The lines of a picture with the columns of each table read one after the other.
 *
 * <p>Reading row by row runs the wording of one cell into the cell beside it wherever a cell takes more
 * than one line. Here the lines left of the gutter of a table are read first and the lines right of it
 * after them, and either side can hold a further gutter. A row crossing the gutter ends the table, as a
 * full line of a paragraph does. Rows outside a table keep their place.
 *
 * @param rows the lines of the picture, row by row, each row left to right and none of them empty
 */
record ColumnOrder(List<List<ReadLine>> rows) {

    ColumnOrder {
        rows = List.copyOf(rows);
    }

    /**
     * Orders the lines column by column inside each table.
     *
     * @return every line of the picture, in rows of that order
     */
    List<List<ReadLine>> ordered() {
        List<List<ReadLine>> ordered = new ArrayList<>();
        int at = 0;
        while (at < this.rows().size()) {
            Optional<ScannedTable> table = this.table(at);
            ordered.addAll(table.map(ScannedTable::columns).orElse(List.of(this.rows().get(at))));
            at += table.map(found -> found.rows().size()).orElse(1);
        }
        return List.copyOf(ordered);
    }

    /*
     * Each gap of the row may be the gutter of a table opening there, and the one most rows share is.
     */
    private Optional<ScannedTable> table(int from) {
        List<ReadLine> first = this.rows().get(from);
        return IntStream.range(1, first.size())
            .mapToObj(at -> Gutter.between(first.get(at - 1), first.get(at)))
            .map(gutter -> this.below(from, gutter))
            .filter(ScannedTable::divided)
            .max(Comparator.comparingLong(ScannedTable::shared));
    }

    private ScannedTable below(int from, Gutter gutter) {
        Gutter kept = gutter;
        int end = from + 1;
        while (end < this.rows().size() && kept.narrowed(this.rows().get(end)).open()) {
            kept = kept.narrowed(this.rows().get(end));
            end += 1;
        }
        return new ScannedTable(this.rows().subList(from, end), kept);
    }
}
