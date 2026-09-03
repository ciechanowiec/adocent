package eu.ciechanowiec.adocent.model;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.LongBuffer;

/**
 * One block of whole-number values in the shape a model reads them in.
 *
 * <p>A model that reads text reads it as the numbers a vocabulary gives its pieces, and as the
 * flags that say which of those positions carry a piece. Those are whole numbers rather than the
 * floating-point values a picture folds into, so they are carried by their own tensor. The values
 * are copied in and never handed out, so a tensor read once is the same tensor however many models
 * read it.
 */
public final class TokenTensor {

    private final long[] values;

    private final long[] shape;

    /**
     * Creates a tensor out of values and the shape they fold into.
     *
     * @param values the values, in row-major order of the shape
     * @param shape  the extent of every axis, outermost first
     */
    public TokenTensor(long[] values, long... shape) {
        this.values = values.clone();
        this.shape = shape.clone();
    }

    /**
     * Reads the extent of one axis.
     *
     * @param axis the axis, outermost first
     * @return how many positions the axis holds
     */
    public long extent(int axis) {
        return this.shape[axis];
    }

    /**
     * Reads the shape.
     *
     * @return a copy of the extent of every axis, outermost first
     */
    public long[] shape() {
        return this.shape.clone();
    }

    /**
     * Writes the values into a buffer a model can read directly.
     *
     * @return a fresh buffer in native byte order, positioned at the first value
     */
    public LongBuffer buffer() {
        LongBuffer direct = ByteBuffer.allocateDirect(this.values.length * Long.BYTES)
            .order(ByteOrder.nativeOrder())
            .asLongBuffer();
        direct.put(this.values);
        direct.rewind();
        return direct;
    }
}
