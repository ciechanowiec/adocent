package eu.ciechanowiec.adocent.rule.source;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * One block of floating-point values in the shape a recognition model reads or writes it in.
 *
 * <p>A model reads a picture as a block of numbers and answers with another, and the shape says how
 * the numbers fold into axes: a picture folds into one batch, three channels, its rows and its
 * columns. The values are copied in and never handed out, so a tensor read once is the same tensor
 * however many models or decoders read it.
 */
final class Tensor {

    private final float[] values;

    private final long[] shape;

    /**
     * Creates a tensor out of values and the shape they fold into.
     *
     * @param values the values, in row-major order of the shape
     * @param shape  the extent of every axis, outermost first
     */
    Tensor(float[] values, long... shape) {
        this.values = values.clone();
        this.shape = shape.clone();
    }

    /**
     * Reads a tensor out of a buffer a model answered with.
     *
     * @param buffer the values, positioned at the first one
     * @param shape  the extent of every axis, outermost first
     * @return the tensor
     */
    static Tensor read(FloatBuffer buffer, long... shape) {
        float[] values = new float[buffer.remaining()];
        buffer.get(values);
        return new Tensor(values, shape);
    }

    /**
     * Reads one value.
     *
     * @param index the position of the value in row-major order
     * @return the value
     */
    float at(int index) {
        return this.values[index];
    }

    /**
     * Reads the extent of one axis.
     *
     * @param axis the axis, outermost first
     * @return how many positions the axis holds
     */
    long extent(int axis) {
        return this.shape[axis];
    }

    /**
     * Reads the shape.
     *
     * @return a copy of the extent of every axis, outermost first
     */
    long[] shape() {
        return this.shape.clone();
    }

    /**
     * Writes the values into a buffer a model can read directly.
     *
     * @return a fresh buffer in native byte order, positioned at the first value
     */
    FloatBuffer buffer() {
        FloatBuffer direct = ByteBuffer.allocateDirect(this.values.length * Float.BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer();
        direct.put(this.values);
        direct.rewind();
        return direct;
    }
}
