package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * The bytes of a picture, read as the numbers and names its format stores in them.
 *
 * <p>Every number is unsigned. A read past the end of the bytes ends in an
 * {@link IndexOutOfBoundsException}, which the reader of a picture reports as a picture cut short.
 */
final class PictureBytes {

    private final byte[] bytes;

    private final ByteOrder order;

    private PictureBytes(byte[] bytes, ByteOrder order) {
        this.bytes = bytes;
        this.order = order;
    }

    /**
     * Gives the bytes, numbers stored with the most significant byte first.
     *
     * @param bytes the bytes
     * @return the bytes, read in that order
     */
    static PictureBytes big(byte[] bytes) {
        return new PictureBytes(bytes.clone(), ByteOrder.BIG_ENDIAN);
    }

    /**
     * Gives the same bytes, numbers stored in another order.
     *
     * @param other the order
     * @return the bytes, read in that order
     */
    PictureBytes ordered(ByteOrder other) {
        return new PictureBytes(this.bytes, other);
    }

    /**
     * Gives the bytes, as many as there are.
     *
     * @return the count of the bytes
     */
    int length() {
        return this.bytes.length;
    }

    /**
     * Reads one byte.
     *
     * @param offset where the byte stands
     * @return the byte
     */
    int unsigned(int offset) {
        return Byte.toUnsignedInt(this.buffer().get(offset));
    }

    /**
     * Reads a number of two bytes.
     *
     * @param offset where the number starts
     * @return the number
     */
    int pair(int offset) {
        return Short.toUnsignedInt(this.buffer().getShort(offset));
    }

    /**
     * Reads a number of four bytes.
     *
     * @param offset where the number starts
     * @return the number
     */
    long quad(int offset) {
        return Integer.toUnsignedLong(this.buffer().getInt(offset));
    }

    /**
     * Tells whether a name is stored at a place.
     *
     * @param offset where the name would start
     * @param name   the name, in ASCII
     * @return whether the bytes there are the name
     */
    boolean holds(int offset, String name) {
        byte[] expected = name.getBytes(StandardCharsets.ISO_8859_1);
        int end = offset + expected.length;
        return end <= this.length() && Arrays.equals(this.bytes, offset, end, expected, 0, expected.length);
    }

    private ByteBuffer buffer() {
        return ByteBuffer.wrap(this.bytes).order(this.order);
    }
}
