package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Boxes that overlap each other along the height read left to right as one row, boxes that also
 * overlap along the width read as one box, a tall capital that starts lower than its line still
 * reads at the head of its row, and a box further down reads after them.
 */
class LineOrderTest {

    private static final TextBox RIGHT_OF_FIRST_ROW = new TextBox(100, 0, 150, 20);

    private static final TextBox LEFT_OF_FIRST_ROW = new TextBox(0, 5, 50, 25);

    private static final TextBox SECOND_ROW = new TextBox(50, 40, 90, 60);

    private static final TextBox LINE = new TextBox(30, 0, 200, 20);

    private static final TextBox CAPITAL = new TextBox(0, 8, 25, 28);

    private static final TextBox WORD_START = new TextBox(0, 0, 60, 20);

    private static final TextBox WORD_END = new TextBox(50, 2, 120, 22);

    private static final TextBox WORD = new TextBox(0, 0, 120, 22);

    @Test
    void readsRowByRowAndLeftToRightWithinARow() {
        List<List<TextBox>> rows = new LineOrder(List.of(SECOND_ROW, RIGHT_OF_FIRST_ROW, LEFT_OF_FIRST_ROW)).rows();
        assertEquals(List.of(List.of(LEFT_OF_FIRST_ROW, RIGHT_OF_FIRST_ROW), List.of(SECOND_ROW)), rows);
    }

    @Test
    void readsTwoBoxesOverlappingAlongTheWidthAsOne() {
        assertEquals(List.of(List.of(WORD)), new LineOrder(List.of(WORD_END, WORD_START)).rows());
    }

    @Test
    void readsATallCapitalAtTheHeadOfTheLineItOverlaps() {
        assertEquals(List.of(List.of(CAPITAL, LINE)), new LineOrder(List.of(LINE, CAPITAL)).rows());
    }
}
