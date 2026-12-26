package eu.ciechanowiec.adocent.convert.pdf;

import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.IntStream;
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

    COLOR(41, 2, 8, false),
    GRAY(42, 0, 8, false),
    DEEP_GRAY(43, 0, 16, false),
    PALETTE(44, 3, 8, false),
    COLOR_KEY(45, 2, 8, false),
    SMALL_PALETTE(49, 3, 4, false),
    TRANSLUCENT_PALETTE(46, 3, 8, true),
    TRANSLUCENT_SMALL_PALETTE(51, 3, 4, true),
    COLOR_ALPHA(47, 6, 8, true),
    GRAY_ALPHA(48, 4, 8, true);

    private static final int HEIGHT = 24;

    private static final int BITS = 8;

    private static final int NIBBLE = 4;

    private static final int NIBBLE_MASK = 0xF;

    private static final int COLOR_BANDS = 3;

    private static final int COLUMN_STEP = 7;

    private static final int ROW_STEP = 13;

    private static final int BAND_STEP = 29;

    private static final int ENTRIES = 256;

    private static final int DEEP = 16;

    private final int width;

    private final int colorType;

    private final int depth;

    private final boolean split;

    PngKind(int width, int colorType, int depth, boolean split) {
        this.width = width;
        this.colorType = colorType;
        this.depth = depth;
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
        PngFile written = this == COLOR_KEY ? saved.withTransparency(this.key()) : saved;
        Files.write(directory.resolve(this.file()), written.bytes());
        return written;
    }

    /**
     * Gives the samples a reader decodes from the colors of the picture, row after row, each sample in as
     * many bits as its depth takes, most significant first, and each row filled up to a whole byte.
     *
     * @return the samples
     */
    byte[] colorSamples() {
        ByteArrayOutputStream samples = new ByteArrayOutputStream();
        IntStream.range(0, HEIGHT).forEach(row -> samples.writeBytes(this.packedRow(row)));
        return samples.toByteArray();
    }

    /**
     * Gives the samples a reader decodes from the mask of a split picture, one byte for each pixel: the
     * opacity of the palette entry of the pixel, or the alpha sample of the pixel.
     *
     * @return the samples
     */
    byte[] maskSamples() {
        ByteArrayOutputStream samples = new ByteArrayOutputStream();
        boolean palette = this.colorType() == PngLayout.PALETTE;
        this.pixels()
            .map(pixel -> palette ? PngLayout.opacity(this.sample(pixel, 0)) : this.sample(pixel, this.colorBands()))
            .forEach(samples::write);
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
            case COLOR, COLOR_KEY, COLOR_ALPHA -> COLOR_BANDS;
            default -> 1;
        };
    }

    private int sample(int pixel, int band) {
        int column = pixel % this.width();
        int row = pixel / this.width();
        int place = column * COLUMN_STEP + row * ROW_STEP;
        int base = (place + band * BAND_STEP) % ENTRIES;
        return switch (this.depth) {
            case DEEP -> base << BITS | (column + row) % ENTRIES;
            case BITS -> base;
            default -> base % (1 << this.depth);
        };
    }

    /*
     * One row of color samples packed as a reader decodes it, taken apart into nibbles so that samples
     * of four, eight and sixteen bits pack the same way.
     */
    private byte[] packedRow(int row) {
        int[] nibbles = IntStream.range(row * this.width(), (row + 1) * this.width())
            .flatMap(pixel -> IntStream.range(0, this.colorBands()).map(band -> this.sample(pixel, band)))
            .flatMap(this::nibbles)
            .toArray();
        int[] whole = Arrays.copyOf(nibbles, nibbles.length + nibbles.length % 2);
        byte[] packed = new byte[whole.length / 2];
        IntStream.range(0, packed.length)
            .forEach(index -> packed[index] = (byte) (whole[2 * index] << NIBBLE | whole[2 * index + 1]));
        return packed;
    }

    private IntStream nibbles(int sample) {
        return IntStream.range(0, this.depth / NIBBLE)
            .map(index -> sample >> (this.depth - NIBBLE * (index + 1)) & NIBBLE_MASK);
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
        BufferedImage canvas = new PngLayout(this.colorType(), this.depth, this.split()).specifier()
            .createBufferedImage(this.width(), HEIGHT);
        WritableRaster raster = canvas.getRaster();
        this.pixels().forEach(
            pixel -> IntStream.range(0, raster.getNumBands()).forEach(
                band -> raster.setSample(pixel % this.width(), pixel / this.width(), band, this.sample(pixel, band))
            )
        );
        return canvas;
    }
}
