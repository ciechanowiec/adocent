package eu.ciechanowiec.adocent.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A tensor reads back what it was made of, and what a model is handed reads back as the tensor.
 */
class TensorTest {

    private static final float[] VALUES = {0.25F, -0.5F, 1.0F, 0.0F, 0.75F, -1.0F};

    private static final long[] SHAPE = {1, 2, 3};

    private static final int LAST = 5;

    private static final int INNER_AXIS = 2;

    private static final long INNER_EXTENT = 3;

    private static final float EXACT = 0.0F;

    @Test
    void readsTheValueAtAPosition() {
        assertEquals(-1.0F, new Tensor(VALUES, SHAPE).at(LAST), EXACT);
    }

    @Test
    void readsTheExtentOfAnAxis() {
        assertEquals(INNER_EXTENT, new Tensor(VALUES, SHAPE).extent(INNER_AXIS));
    }

    @Test
    void readsBackFromTheBufferItWrites() {
        Tensor tensor = new Tensor(VALUES, SHAPE);
        Tensor read = Tensor.read(tensor.buffer(), tensor.shape());
        float[] values = new float[VALUES.length];
        for (int at = 0; at < values.length; at += 1) {
            values[at] = read.at(at);
        }
        assertArrayEquals(VALUES, values, EXACT);
        assertArrayEquals(SHAPE, read.shape());
    }
}
