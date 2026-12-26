package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * How a graded word list is read, including the lines that carry no grade.
 *
 * <p>The lists the JAR carries hold no blank line and no malformed row, so the reader is shown both
 * on a sample list of its own, together with a later list that corrects an earlier one.
 */
class GradedWordsTest {

    private static final String SAMPLE = "/readability/sample-grades.tsv";

    private static final String CORRECTIONS = "/readability/sample-corrections.tsv";

    private static final int TABLE = 11;

    private static final int HOUSE = 20;

    private static final int CORRECTED_HOUSE = 25;

    @Test
    void readsGradedRowsAndSkipsCommentsBlankLinesAndMalformedRows() {
        assertEquals(Map.of("stół", TABLE, "dom", HOUSE), new GradedWords(List.of(SAMPLE)).assembled());
    }

    @Test
    void letsALaterListCorrectAnEarlierOne() {
        assertEquals(
            Map.of("stół", TABLE, "dom", CORRECTED_HOUSE), new GradedWords(List.of(SAMPLE, CORRECTIONS)).assembled()
        );
    }
}
