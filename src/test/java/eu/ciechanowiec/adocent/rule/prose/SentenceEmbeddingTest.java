package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.model.Tensor;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * A direction is the mean of the blocks the model answered with, scaled to unit length, the cosine
 * of a direction with itself is one, and the cosine of two directions is the number a stream of
 * their products sums to, bit for bit.
 */
class SentenceEmbeddingTest {

    private static final float[] HIDDEN = {1F, 0F, 0F, 0F, 1F, 0F};

    private static final long[] SHAPE = {1, 2, 3};

    private static final float HALF_ROOT_TWO = 0.707_106_8F;

    private static final float[] POOLED = {HALF_ROOT_TWO, HALF_ROOT_TWO, 0F};

    private static final float CLOSE = 1e-6F;

    private static final long SEED = 20_260_904L;

    private static final int TRIALS = 200;

    private static final int WIDTH = 384;

    private static final float CENTERED = 0.5F;

    @Test
    void poolsTheBlocksIntoAUnitDirection() {
        assertArrayEquals(POOLED, SentenceEmbedding.pooled(new Tensor(HIDDEN, SHAPE)).values(), CLOSE);
    }

    @Test
    void measuresADirectionAgainstItselfAsOne() {
        SentenceEmbedding embedding = SentenceEmbedding.pooled(new Tensor(HIDDEN, SHAPE));
        assertEquals(1D, embedding.cosine(embedding), CLOSE);
    }

    @Test
    void sumsTheProductsTheWayAStreamOfDoublesDoes() {
        Random random = new Random(SEED);
        assertEquals(TRIALS, IntStream.range(0, TRIALS).filter(_ -> agrees(random)).count());
    }

    private static boolean agrees(Random random) {
        float[] left = drawn(random);
        float[] right = drawn(random);
        double streamed = IntStream.range(0, WIDTH).mapToDouble(axis -> (double) left[axis] * right[axis]).sum();
        double looped = new SentenceEmbedding(left).cosine(new SentenceEmbedding(right));
        return Double.doubleToLongBits(streamed) == Double.doubleToLongBits(looped);
    }

    private static float[] drawn(Random random) {
        float[] values = new float[WIDTH];
        for (int axis = 0; axis < WIDTH; axis += 1) {
            values[axis] = random.nextFloat() - CENTERED;
        }
        return values;
    }
}
