package eu.ciechanowiec.adocent.convert;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import javax.imageio.ImageTypeSpecifier;
import lombok.SneakyThrows;

/**
 * Every kind of PNG picture the PDF backend reads, each drawn from samples known in advance.
 *
 * <p>Every picture is saved without compression, the way a program that favors saving speed over size
 * leaves one, so the pixel data stored in its file differs from anything the backend would deflate on
 * its own. Each kind has a width of its own, which tells its picture apart from the others in a PDF.
 * A kind is split when its transparency is held in its pixel data, as an alpha channel or a palette with
 * transparent entries, which the backend draws as colors and a mask apart.
 */
enum PngKind {

    COLOR(41, 2, false),
    GRAY(42, 0, false),
    DEEP_GRAY(43, 0, false),
    PALETTE(44, 3, false),
    COLOR_KEY(45, 2, false),
    TRANSLUCENT_PALETTE(46, 3, true),
    COLOR_ALPHA(47, 6, true),
    GRAY_ALPHA(48, 4, true);

    private static final int HEIGHT = 24;

    private static final int BYTE = 0xFF;

    private static final int SHIFT = 8;

    private static final int COLUMN_STEP = 7;

    private static final int ROW_STEP = 13;

    private static final int BAND_STEP = 29;

    private static final int ENTRIES = 256;

    private static final int GREEN_STEP = 3;

    private static final int ALPHA_STEP = 5;

    private static final int DEEP = 16;

    private final int width;

    private final int colorType;

    private final boolean split;

    PngKind(int width, int colorType, boolean split) {
        this.width = width;
        this.colorType = colorType;
        this.split = split;
    }

    /**
     * Gives the width of the picture, which no other kind shares.
     *
     * @return the width in pixels
     */
    int width() {
        return this.width;
    }

    /**
     * Gives the color type the header of the picture declares.
     *
     * @return the PNG color type
     */
    int colorType() {
        return this.colorType;
    }

    /**
     * Says whether the backend draws the picture as colors and a mask apart.
     *
     * @return whether the picture is split
     */
    boolean split() {
        return this.split;
    }

    /**
     * Gives the name of the file the picture is written to.
     *
     * @return the file name
     */
    String file() {
        return this.name().toLowerCase(Locale.ROOT).replace('_', '-') + ".png";
    }

    /**
     * Writes the picture into a directory.
     *
     * @param directory the directory to write into
     * @return the file written
     */
    @SneakyThrows
    PngFile writtenTo(Path directory) {
        PngFile saved = PngFile.uncompressed(this.drawn());
        PngFile written = this == COLOR_KEY ? saved.withChunkBeforePixelData("tRNS", this.key()) : saved;
        Files.write(directory.resolve(this.file()), written.bytes());
        return written;
    }

    /**
     * Gives the samples a reader decodes from the colors of the picture, pixel after pixel, each sample
     * in as many bytes as its depth takes, most significant first.
     *
     * @return the samples
     */
    byte[] colorSamples() {
        ByteArrayOutputStream samples = new ByteArrayOutputStream();
        this.pixels().forEach(
            pixel -> IntStream.range(0, this.colorBands())
                .forEach(band -> this.written(samples, this.sample(pixel, band)))
        );
        return samples.toByteArray();
    }

    /**
     * Gives the samples a reader decodes from the mask of a picture with an alpha channel, one byte for each
     * pixel.
     *
     * @return the samples
     */
    byte[] maskSamples() {
        ByteArrayOutputStream samples = new ByteArrayOutputStream();
        this.pixels().forEach(pixel -> samples.write(this.sample(pixel, this.colorBands())));
        return samples.toByteArray();
    }

    /**
     * Gives the color the picture marks transparent, as the stream of a picture with one transparent
     * color names it: every component twice, as the lowest and the highest value masked.
     *
     * @return the masked range of each component
     */
    int[] keyRange() {
        return IntStream.range(0, this.colorBands())
            .flatMap(band -> IntStream.of(this.sample(0, band), this.sample(0, band)))
            .toArray();
    }

    /*
     * The pixels of the picture, numbered row after row.
     */
    private IntStream pixels() {
        return IntStream.range(0, this.width() * HEIGHT);
    }

    private int colorBands() {
        return switch (this) {
            case COLOR, COLOR_KEY, COLOR_ALPHA -> 3;
            default -> 1;
        };
    }

    private int sample(int pixel, int band) {
        int column = pixel % this.width();
        int row = pixel / this.width();
        int base = (column * COLUMN_STEP + row * ROW_STEP + band * BAND_STEP) % ENTRIES;
        return this == DEEP_GRAY ? base << SHIFT | (column + row) % ENTRIES : base;
    }

    private void written(ByteArrayOutputStream samples, int sample) {
        if (this == DEEP_GRAY) {
            samples.write(sample >> SHIFT);
        }
        samples.write(sample & BYTE);
    }

    /*
     * The tRNS data that marks the color of the first pixel transparent, which the writer offers no way
     * to write for a color picture.
     */
    private byte[] key() {
        ByteBuffer key = ByteBuffer.allocate(Short.BYTES * this.colorBands());
        IntStream.range(0, this.colorBands()).forEach(band -> key.putShort((short) this.sample(0, band)));
        return key.array();
    }

    private BufferedImage drawn() {
        BufferedImage canvas = this.specifier().createBufferedImage(this.width(), HEIGHT);
        WritableRaster raster = canvas.getRaster();
        this.pixels().forEach(
            pixel -> IntStream.range(0, raster.getNumBands()).forEach(
                band -> raster.setSample(pixel % this.width(), pixel / this.width(), band, this.sample(pixel, band))
            )
        );
        return canvas;
    }

    private ImageTypeSpecifier specifier() {
        ColorSpace standard = ColorSpace.getInstance(ColorSpace.CS_sRGB);
        return switch (this) {
            case COLOR, COLOR_KEY -> ImageTypeSpecifier.createInterleaved(
                standard, new int[] {0, 1, 2}, DataBuffer.TYPE_BYTE, false, false
            );
            case COLOR_ALPHA -> ImageTypeSpecifier.createInterleaved(
                standard, new int[] {0, 1, 2, 3}, DataBuffer.TYPE_BYTE, true, false
            );
            case GRAY -> ImageTypeSpecifier.createGrayscale(SHIFT, DataBuffer.TYPE_BYTE, false);
            case DEEP_GRAY -> ImageTypeSpecifier.createGrayscale(DEEP, DataBuffer.TYPE_USHORT, false);
            case GRAY_ALPHA -> ImageTypeSpecifier.createGrayscale(SHIFT, DataBuffer.TYPE_BYTE, false, false);
            case PALETTE -> palette(table(_ -> BYTE));
            case TRANSLUCENT_PALETTE -> palette(table(PngKind::alpha));
        };
    }

    /*
     * A palette of colors no gray ramp could stand for, so the writer keeps it a palette.
     */
    private static ImageTypeSpecifier palette(byte[] alphas) {
        return ImageTypeSpecifier.createIndexed(
            table(entry -> entry), table(entry -> BYTE - entry), table(entry -> entry * GREEN_STEP % ENTRIES),
            alphas, SHIFT, DataBuffer.TYPE_BYTE
        );
    }

    private static byte[] table(IntUnaryOperator entry) {
        byte[] table = new byte[ENTRIES];
        IntStream.range(0, ENTRIES).forEach(index -> table[index] = (byte) entry.applyAsInt(index));
        return table;
    }

    /*
     * An opacity below full for every entry, because the writer moves a fully opaque entry to the end
     * of a palette that has transparent ones, which would number every entry after it anew.
     */
    private static int alpha(int entry) {
        return entry * ALPHA_STEP % BYTE;
    }
}
