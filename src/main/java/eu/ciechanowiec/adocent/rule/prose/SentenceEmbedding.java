package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.model.Tensor;
import java.util.stream.IntStream;

/**
 * One sentence as the direction the embedding model reads it in.
 *
 * <p>The model answers with one block of numbers per piece of the sentence, and the sentence is
 * read as the mean of those blocks scaled to unit length, so that the cosine of two sentences is
 * the dot product of their directions. Two sentences that say the same thing point the same way.
 */
final class SentenceEmbedding {

    private static final int PIECES = 1;

    private static final int WIDTH = 2;

    private final float[] values;

    /**
     * Creates a direction out of its values.
     *
     * @param values the direction, of unit length
     */
    SentenceEmbedding(float... values) {
        this.values = values.clone();
    }

    /**
     * Reads the direction out of what the model answered with.
     *
     * @param hidden the block the model answered with: one batch, the pieces, and the width
     * @return the direction
     */
    static SentenceEmbedding pooled(Tensor hidden) {
        int pieces = (int) hidden.extent(PIECES);
        int width = (int) hidden.extent(WIDTH);
        double[] sums = IntStream.range(0, width)
            .mapToDouble(axis -> IntStream.range(0, pieces).mapToDouble(piece -> hidden.at(piece * width + axis)).sum())
            .toArray();
        double norm = Math.sqrt(IntStream.range(0, width).mapToDouble(axis -> sums[axis] * sums[axis]).sum());
        float[] values = new float[width];
        for (int axis = 0; axis < width; axis += 1) {
            values[axis] = (float) (sums[axis] / norm);
        }
        return new SentenceEmbedding(values);
    }

    /**
     * Reads the direction.
     *
     * @return a copy of the values
     */
    float[] values() {
        return this.values.clone();
    }

    /**
     * Measures how closely another sentence points the same way.
     *
     * <p>The products are summed with the compensation a stream of doubles sums with, so that the
     * cosine is the same number to the last bit however the products are added up. The cosine is
     * asked of every earlier sentence, which is why the products are added in a loop of their own
     * rather than through a stream over them.
     *
     * @param other the other sentence
     * @return the cosine of the angle between the two directions
     */
    double cosine(SentenceEmbedding other) {
        double sum = 0D;
        double carried = 0D;
        for (int axis = 0; axis < this.values.length; axis += 1) {
            double corrected = (double) this.values[axis] * other.values[axis] - carried;
            double next = sum + corrected;
            carried = next - sum - corrected;
            sum = next;
        }
        return sum - carried;
    }
}
