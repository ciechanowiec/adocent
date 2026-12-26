package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The counts of prose with no word or no sentence give no index, so taking the last paragraph away
 * from a document leaves a measure of nothing rather than a division by zero.
 */
class ProseTallyTest {

    @ParameterizedTest
    @CsvSource({"0, 0, 0", "0, 0, 2", "12, 3, 0"})
    void measuresProseWithoutAWordOrASentenceAsNothing(long words, long lengthy, long sentences) {
        ProseTally tally = new ProseTally(words, lengthy, sentences);
        assertTrue(tally.empty());
        assertEquals(0, tally.value());
    }

    @ParameterizedTest
    @CsvSource({"20, 5, 2, 35", "8, 2, 4, 27"})
    void measuresProseWithWordsAndSentencesByTheIndex(long words, long lengthy, long sentences, double index) {
        ProseTally tally = new ProseTally(words, lengthy, sentences);
        assertFalse(tally.empty());
        assertEquals(index, tally.value());
    }

    @ParameterizedTest
    @CsvSource({"20, 5, 2", "8, 2, 4"})
    void leavesNothingWhenTheOnlyParagraphIsTakenAway(long words, long lengthy, long sentences) {
        ProseTally paragraph = new ProseTally(words, lengthy, sentences);
        ProseTally whole = ProseTally.sum(List.of(paragraph));
        assertTrue(whole.without(paragraph).empty());
        assertEquals(0, whole.without(paragraph).value());
    }
}
