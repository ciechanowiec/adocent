package eu.ciechanowiec.adocent.scaling;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * The growth of the time of a piece of work tells work independent of its input from work over its
 * input, and work over its input from work over every pair of it.
 */
class TimeGrowthTest {

    /*
     * Steps enough for the smaller input of the linear work to take some ten milliseconds.
     */
    private static final int STEPS = 10_000_000;

    /*
     * Elements enough for the smaller input of the quadratic work to take some ten milliseconds.
     */
    private static final int ELEMENTS = 3_000;

    @Test
    void acceptsWorkIndependentOfItsInputAsConstant() {
        Collection<Long> answers = new ArrayList<>();
        assertDoesNotThrow(
            () -> new TimeGrowth("Summing a fixed number of elements", STEPS).assertConstant(
                (_, round) -> () -> answers.add(sum(STEPS, round))
            )
        );
        assertFalse(answers.isEmpty());
    }

    @Test
    void refusesWorkOverEachElementAsConstant() {
        Collection<Long> answers = new ArrayList<>();
        AssertionError failure = assertThrows(
            AssertionError.class,
            () -> new TimeGrowth("Summing every element once", STEPS).assertConstant(
                (size, round) -> () -> answers.add(sum(size, round))
            )
        );
        assertFalse(answers.isEmpty());
        String message = String.valueOf(failure.getMessage());
        assertTrue(message.startsWith("Summing every element once took"), message);
    }

    @Test
    void acceptsWorkOverEachElementOnce() {
        Collection<Long> answers = new ArrayList<>();
        assertDoesNotThrow(
            () -> new TimeGrowth("Summing every element once", STEPS).assertLinear(
                (size, round) -> () -> answers.add(sum(size, round))
            )
        );
        assertFalse(answers.isEmpty());
    }

    @Test
    void refusesWorkOverEveryPairOfElements() {
        Collection<Long> answers = new ArrayList<>();
        AssertionError failure = assertThrows(
            AssertionError.class,
            () -> new TimeGrowth("Summing every pair of elements", ELEMENTS).assertLinear(
                (size, round) -> () -> answers.add(
                    IntStream.range(0, size).mapToLong(element -> sum(size, element + round)).sum()
                )
            )
        );
        assertFalse(answers.isEmpty());
        String message = String.valueOf(failure.getMessage());
        assertTrue(message.startsWith("Summing every pair of elements took"), message);
    }

    /*
     * The answer of the work is kept by the caller, so that the compiler cannot leave out work nobody
     * reads.
     */
    private static long sum(int size, int offset) {
        long total = 0;
        for (int step = 0; step < size; step++) {
            total += (step ^ offset) % 7;
        }
        return total;
    }
}
