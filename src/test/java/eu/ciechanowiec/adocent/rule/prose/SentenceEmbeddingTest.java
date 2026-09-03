package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.model.Tensor;
import org.junit.jupiter.api.Test;

/**
 * A direction is the mean of the blocks the model answered with, scaled to unit length, and the
 * cosine of a direction with itself is one.
 */
class SentenceEmbeddingTest {

    private static final float[] HIDDEN = {1F, 0F, 0F, 0F, 1F, 0F};

    private static final long[] SHAPE = {1, 2, 3};

    private static final float HALF_ROOT_TWO = 0.707_106_8F;

    private static final float[] POOLED = {HALF_ROOT_TWO, HALF_ROOT_TWO, 0F};

    private static final float CLOSE = 1e-6F;

    @Test
    void poolsTheBlocksIntoAUnitDirection() {
        assertArrayEquals(POOLED, SentenceEmbedding.pooled(new Tensor(HIDDEN, SHAPE)).values(), CLOSE);
    }

    @Test
    void measuresADirectionAgainstItselfAsOne() {
        SentenceEmbedding embedding = SentenceEmbedding.pooled(new Tensor(HIDDEN, SHAPE));
        assertEquals(1D, embedding.cosine(embedding), CLOSE);
    }
}
