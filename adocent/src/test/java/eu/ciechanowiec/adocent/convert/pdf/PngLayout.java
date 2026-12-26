package eu.ciechanowiec.adocent.convert.pdf;

import java.awt.color.ColorSpace;
import java.awt.image.DataBuffer;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import javax.imageio.ImageTypeSpecifier;

/**
 * The layout of the samples the PNG writer is handed for a picture: a palette, colors or a gray, at a
 * depth, with or without transparency in its pixels.
 *
 * @param colorType the PNG color type the writer is to declare
 * @param depth     the bits of one sample
 * @param split     whether the transparency of the picture is in its pixels
 */
record PngLayout(int colorType, int depth, boolean split) {

    /**
     * The color type of a picture drawn from a palette.
     */
    static final int PALETTE = 3;

    private static final int COLOR = 2;

    private static final int COLOR_ALPHA = 6;

    private static final int BITS = 8;

    private static final int DEEP = 16;

    private static final int OPAQUE = 0xFF;

    private static final int GREEN_STEP = 3;

    private static final int ALPHA_STEP = 5;

    /**
     * Gives the opacity of one palette entry of a palette with transparent entries.
     *
     * <p>Every entry is below full opacity, because the writer moves a fully opaque entry to the end of a
     * palette that has transparent ones, which would number every entry after it anew.
     *
     * @param entry the number of the entry
     * @return the opacity
     */
    static int opacity(int entry) {
        return entry * ALPHA_STEP % OPAQUE;
    }

    /**
     * Gives the layout the writer is handed.
     *
     * @return the layout
     */
    ImageTypeSpecifier specifier() {
        return switch (this.colorType()) {
            case PALETTE -> this.palette();
            case COLOR, COLOR_ALPHA -> this.color();
            default -> this.gray();
        };
    }

    /*
     * A palette of an entry for every number the depth can hold, in colors no gray ramp could stand for,
     * so the writer keeps it a palette.
     */
    private ImageTypeSpecifier palette() {
        int entries = 1 << this.depth();
        IntUnaryOperator opacity = this.split() ? PngLayout::opacity : _ -> OPAQUE;
        return ImageTypeSpecifier.createIndexed(
            table(entries, entry -> entry), table(entries, entry -> OPAQUE - entry),
            table(entries, entry -> entry * GREEN_STEP % (OPAQUE + 1)), table(entries, opacity), this.depth(),
            DataBuffer.TYPE_BYTE
        );
    }

    private ImageTypeSpecifier color() {
        int[] bands = this.split() ? new int[] {0, 1, 2, 3} : new int[] {0, 1, 2};
        return ImageTypeSpecifier.createInterleaved(
            ColorSpace.getInstance(ColorSpace.CS_sRGB), bands, DataBuffer.TYPE_BYTE, this.split(), false
        );
    }

    private ImageTypeSpecifier gray() {
        if (this.split()) {
            return ImageTypeSpecifier.createGrayscale(BITS, DataBuffer.TYPE_BYTE, false, false);
        }
        int type = this.depth() == DEEP ? DataBuffer.TYPE_USHORT : DataBuffer.TYPE_BYTE;
        return ImageTypeSpecifier.createGrayscale(this.depth(), type, false);
    }

    private static byte[] table(int entries, IntUnaryOperator entry) {
        byte[] table = new byte[entries];
        IntStream.range(0, entries).forEach(index -> table[index] = (byte) entry.applyAsInt(index));
        return table;
    }
}
