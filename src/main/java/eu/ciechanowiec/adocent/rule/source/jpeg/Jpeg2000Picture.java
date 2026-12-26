package eu.ciechanowiec.adocent.rule.source.jpeg;

import java.awt.Point;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferByte;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * One picture the JPEG 2000 decoder answered: 8-bit samples, the channels of each pixel side by side.
 *
 * <p>The channels are gray, gray and opacity, red, green and blue, or red, green, blue and opacity, so
 * an even count is a picture with opacity and a count of three or more is a picture in colour.
 */
final class Jpeg2000Picture {

    private static final int DECODED = 0;

    private static final int MOST_CHANNELS = 4;

    private static final int COLOUR = 3;

    private static final int STATUS = 0;

    private static final int WIDTH = 1;

    private static final int HEIGHT = 2;

    private static final int CHANNELS = 3;

    private final int width;

    private final int height;

    private final int channels;

    private final byte[] samples;

    private Jpeg2000Picture(int width, int height, int channels, byte[] samples) {
        this.width = width;
        this.height = height;
        this.channels = channels;
        this.samples = samples;
    }

    /**
     * Reads what the decoder answered, taking the samples only once the answer says they are there.
     *
     * @param header  gives the integers that open the answer by their place: the status, zero for a
     *                decoded picture, then the width, the height and the channels of each pixel
     * @param samples gives the given number of samples
     * @return the picture, or nothing when the decoder decoded none
     */
    static Optional<Jpeg2000Picture> read(IntUnaryOperator header, IntFunction<byte[]> samples) {
        int status = header.applyAsInt(STATUS);
        int width = header.applyAsInt(WIDTH);
        int height = header.applyAsInt(HEIGHT);
        int channels = header.applyAsInt(CHANNELS);
        long length = (long) width * height * channels;
        boolean sized = width > 0 && height > 0 && length <= Integer.MAX_VALUE;
        boolean shaped = channels >= 1 && channels <= MOST_CHANNELS;
        return status == DECODED && sized && shaped
            ? Optional.of(new Jpeg2000Picture(width, height, channels, samples.apply(Math.toIntExact(length))))
            : Optional.empty();
    }

    /**
     * Gives the picture as an image over the decoded samples, which it shares rather than copies.
     *
     * @return the image
     */
    BufferedImage image() {
        boolean opacity = this.channels % 2 == 0;
        ColorSpace space = ColorSpace.getInstance(this.channels < COLOUR ? ColorSpace.CS_GRAY : ColorSpace.CS_sRGB);
        ColorModel model = new ComponentColorModel(
            space, opacity, false, opacity ? Transparency.TRANSLUCENT : Transparency.OPAQUE, DataBuffer.TYPE_BYTE
        );
        WritableRaster raster = Raster.createInterleavedRaster(
            new DataBufferByte(this.samples, this.samples.length), this.width, this.height, this.width * this.channels,
            this.channels, IntStream.range(0, this.channels).toArray(), new Point()
        );
        // The image carries no properties, which the constructor takes as null.
        return new BufferedImage(model, raster, false, null);
    }
}
