package eu.ciechanowiec.adocent.convert.pdf;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.zip.InflaterInputStream;

/**
 * The rows of a PNG picture whose pixels carry their opacity beside their color.
 *
 * <p>A PDF keeps the colors of a picture apart from its opacity, while such a PNG file keeps each pixel
 * whole: the bytes of its color and then the bytes of its opacity. Each row opens with the number of the
 * PNG filter it was saved with. The filter reads each byte against the byte of the pixel before it and of
 * the row above it that stands for the same thing, so the rows of the colors and the rows of the opacity
 * keep the filter they were saved with once they are taken apart.
 *
 * <p>The Ruby styling of the PDF export reads its pictures through this class, because taking a large
 * picture apart pixel by pixel in Ruby takes seconds.
 */
public final class PngSamples {

    private final byte[] rows;

    private final int width;

    private final int color;

    private final int opacity;

    /**
     * Reads the rows of a picture.
     *
     * @param rows    the inflated rows, each opened by the number of its filter
     * @param width   how many pixels a row holds
     * @param color   how many bytes hold the color of a pixel
     * @param opacity how many bytes hold the opacity of a pixel
     */
    public PngSamples(byte[] rows, int width, int color, int opacity) {
        this.rows = rows.clone();
        this.width = width;
        this.color = color;
        this.opacity = opacity;
    }

    /**
     * Inflates the pixel data a PNG file stores.
     *
     * @param stored the pixel data as it is stored
     * @return the inflated rows
     * @throws IOException when the data is damaged or ends early
     */
    public static byte[] inflated(byte[] stored) throws IOException {
        try (InputStream input = new InflaterInputStream(new ByteArrayInputStream(stored))) {
            return input.readAllBytes();
        }
    }

    /**
     * Gives the rows with the color of each pixel alone.
     *
     * @return the rows of the colors, each opened by the number of its filter
     */
    public byte[] colors() {
        return this.taken(0, this.color);
    }

    /**
     * Gives the rows with the opacity of each pixel alone.
     *
     * @return the rows of the opacity, each opened by the number of its filter
     */
    public byte[] opacity() {
        return this.taken(this.color, this.opacity);
    }

    /*
     * Takes the same part out of every pixel, given where in the pixel it starts and how long it is.
     */
    private byte[] taken(int offset, int length) {
        int row = this.width * this.pixel() + 1;
        int count = this.rows.length / row;
        ByteBuffer taken = ByteBuffer.allocate(count * (this.width * length + 1));
        for (int start = 0; start < count * row; start += row) {
            taken.put(this.rows[start]);
            this.copied(taken, start + 1 + offset, length);
        }
        return taken.array();
    }

    private void copied(ByteBuffer taken, int first, int length) {
        for (int at = 0; at < this.width; at += 1) {
            taken.put(this.rows, first + at * this.pixel(), length);
        }
    }

    private int pixel() {
        return this.color + this.opacity;
    }
}
