package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DetectorTurnsTest {

    private static final long GIBIBYTE = 1L << 30;

    @ParameterizedTest
    @CsvSource({"0, 1", "4, 1", "8, 1", "15, 1", "16, 2", "24, 3", "32, 4", "64, 4", "1024, 4"})
    void searchesOnePictureForEveryEightGibibytesUpToFour(long memory, int turns) {
        assertEquals(turns, DetectorTurns.permitted(memory * GIBIBYTE));
    }
}
