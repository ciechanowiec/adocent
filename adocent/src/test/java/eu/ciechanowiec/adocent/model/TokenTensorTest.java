package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.LongBuffer;
import org.junit.jupiter.api.Test;

/**
 * A token tensor reads back what it was made of, and what a model is handed reads back as the
 * values in their order.
 */
class TokenTensorTest {

    private static final long[] VALUES = {101L, 1996L, 17_053L, 102L};

    private static final long[] SHAPE = {1, 4};

    private static final int INNER_AXIS = 1;

    private static final long INNER_EXTENT = 4;

    @Test
    void readsTheExtentOfAnAxis() {
        assertEquals(INNER_EXTENT, new TokenTensor(VALUES, SHAPE).extent(INNER_AXIS));
    }

    @Test
    void readsBackTheShapeItWasGiven() {
        assertArrayEquals(SHAPE, new TokenTensor(VALUES, SHAPE).shape());
    }

    @Test
    void writesTheValuesInOrderIntoTheBuffer() {
        LongBuffer buffer = new TokenTensor(VALUES, SHAPE).buffer();
        long[] values = new long[VALUES.length];
        buffer.get(values);
        assertArrayEquals(VALUES, values);
    }
}
