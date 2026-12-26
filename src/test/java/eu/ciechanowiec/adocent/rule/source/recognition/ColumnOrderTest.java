package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * A table reads column by column, and everything else on the picture keeps its place.
 */
class ColumnOrderTest {

    private static final int MIDDLE = 300;

    private static final int LAST = 600;

    @Test
    void readsTheLeftColumnOfATableBeforeTheRightOne() {
        List<List<ReadLine>> rows = laid(
            List.of(
                row(at(0, "copper"), at(MIDDLE, "Stir the soup")),
                row(at(0, "kettle"), at(MIDDLE, "and add some salt")),
                row(at(MIDDLE, "to taste"))
            )
        );
        assertEquals(
            List.of("copper", "kettle", "Stir the soup", "and add some salt", "to taste"), read(rows)
        );
    }

    @Test
    void readsEveryColumnOfAWiderTable() {
        List<List<ReadLine>> rows = laid(
            List.of(
                row(at(0, "name"), at(MIDDLE, "baker"), at(LAST, "tailor")),
                row(at(0, "title"), at(MIDDLE, "flour"), at(LAST, "cloth"))
            )
        );
        assertEquals(List.of("name", "title", "baker", "flour", "tailor", "cloth"), read(rows));
    }

    @Test
    void endsATableBeforeALineThatCrossesItsGutter() {
        List<List<ReadLine>> rows = laid(
            List.of(
                row(line(0, LAST, "The table follows this line")),
                row(at(0, "left"), at(MIDDLE, "right")),
                row(at(0, "below"), at(MIDDLE, "under")),
                row(line(0, LAST, "The table precedes this line")),
                row(at(0, "alone"), at(MIDDLE, "beside"))
            )
        );
        assertEquals(
            List.of(
                "The table follows this line", "left", "below", "right", "under", "The table precedes this line",
                "alone beside"
            ),
            read(rows)
        );
    }

    @Test
    void leavesANumberedListInItsRows() {
        List<List<ReadLine>> rows = laid(
            List.of(
                row(line(0, 40, "1.1."), line(80, LAST, "The kitchen opens at noon.")),
                row(line(80, LAST, "It serves warm soup.")),
                row(line(0, 40, "1.2."), line(80, LAST, "The kitchen closes in May."))
            )
        );
        assertEquals(rows, new ColumnOrder(rows).ordered());
    }

    @Test
    void leavesASingleRowOfTwoLinesAlone() {
        List<List<ReadLine>> rows = laid(List.of(row(at(0, "left"), at(MIDDLE, "right"))));
        assertEquals(rows, new ColumnOrder(rows).ordered());
    }

    @Test
    void readsNothingOutOfNoRows() {
        assertEquals(List.of(), new ColumnOrder(List.of()).ordered());
    }

    private static List<String> read(List<List<ReadLine>> rows) {
        return new ColumnOrder(rows).ordered().stream()
            .map(row -> String.join(" ", row.stream().map(ReadLine::text).toList())).toList();
    }

    /*
     * Each row stands 40 pixels below the one before it.
     */
    private static List<List<ReadLine>> laid(List<List<ReadLine>> rows) {
        return IntStream.range(0, rows.size()).mapToObj(
            index -> rows.get(index).stream().map(line -> lowered(line, index * 40)).toList()
        ).toList();
    }

    private static ReadLine lowered(ReadLine line, int by) {
        TextBox box = line.box();
        return new ReadLine(new TextBox(box.left(), box.top() + by, box.right(), box.bottom() + by), line.text());
    }

    private static List<ReadLine> row(ReadLine... lines) {
        return Stream.of(lines).toList();
    }

    private static ReadLine at(int left, String text) {
        return line(left, left + 200, text);
    }

    private static ReadLine line(int left, int right, String text) {
        return new ReadLine(new TextBox(left, 0, right, 20), text);
    }
}
