package eu.ciechanowiec.adocent.convert.docx;

import lombok.experimental.UtilityClass;

/**
 * The size of a PNG picture.
 *
 * <p>The size is the one its header states. The density is the one its physical dimensions state in
 * pixels to the metre, taken as whole pixels to the inch rounded down, and a density stated in no unit,
 * or one that comes to no pixel to the inch, is no density at all. Only the chunks before the image
 * data are read, where the format places the physical dimensions.
 */
@UtilityClass
final class PngSize {

    private static final int WIDTH = 16;

    private static final int HEIGHT = 20;

    private static final int FIRST_CHUNK = 8;

    private static final int CHUNK_FRAME = 12;

    private static final int CHUNK_TYPE = 4;

    private static final int CHUNK_DATA = 8;

    private static final int VERTICAL = 4;

    private static final int UNIT = 8;

    private static final int IN_METRES = 1;

    /*
     * An inch is 254 ten-thousandths of a metre.
     */
    private static final long INCH = 254;

    private static final long METRE = 10_000;

    /**
     * Reads the size of a PNG picture.
     *
     * @param read the bytes of the picture
     * @return the size
     */
    static PictureSize of(PictureBytes read) {
        int width = Math.toIntExact(read.quad(WIDTH));
        int height = Math.toIntExact(read.quad(HEIGHT));
        int offset = FIRST_CHUNK;
        while (offset + CHUNK_DATA <= read.length() && !read.holds(offset + CHUNK_TYPE, "IDAT")) {
            if (read.holds(offset + CHUNK_TYPE, "pHYs") && read.unsigned(offset + CHUNK_DATA + UNIT) == IN_METRES) {
                int data = offset + CHUNK_DATA;
                Density density = new Density(dpi(read.quad(data)), dpi(read.quad(data + VERTICAL)));
                return new PictureSize(width, height, density);
            }
            offset += CHUNK_FRAME + Math.toIntExact(read.quad(offset));
        }
        return new PictureSize(width, height, Density.UNSTATED);
    }

    private static int dpi(long perMetre) {
        long dpi = perMetre * INCH / METRE;
        return dpi == 0 ? Density.UNSTATED.horizontal() : Math.toIntExact(dpi);
    }
}
