package eu.ciechanowiec.adocent.picture;

import lombok.experimental.UtilityClass;

/**
 * The size of a PNG picture.
 *
 * <p>The size is the one its header states. The density is the one its physical dimensions state in
 * pixels to the metre, taken as whole pixels to the inch rounded down, and a density stated in no unit,
 * or one that comes to no pixel to the inch, is no density at all. Only the chunks before the image
 * data are read, where the format places the physical dimensions, and a picture whose bytes end before
 * its image data, or before the end of a chunk standing before it, is cut short.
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

    private static final String PIXELS = "IDAT";

    private static final String PHYSICAL = "pHYs";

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
        int width = counted(read.quad(WIDTH));
        int height = counted(read.quad(HEIGHT));
        int offset = FIRST_CHUNK;
        while (!pixels(read, offset) && !stated(read, offset)) {
            offset = following(read, offset);
        }
        return new PictureSize(
            width, height, pixels(read, offset) ? Density.UNSTATED : density(read, offset + CHUNK_DATA)
        );
    }

    /*
     * Whether the chunk at the offset holds the data of the picture, which every chunk that states its
     * density stands before.
     */
    private static boolean pixels(PictureBytes read, int offset) {
        if (offset + CHUNK_DATA > read.length()) {
            throw new IndexOutOfBoundsException("The PNG ends before its image data");
        }
        return read.holds(offset + CHUNK_TYPE, PIXELS);
    }

    /*
     * Where the chunk after the one at the offset starts.
     */
    private static int following(PictureBytes read, int offset) {
        long next = offset + CHUNK_FRAME + read.quad(offset);
        if (next > read.length()) {
            throw new IndexOutOfBoundsException("A chunk of the PNG runs past its end");
        }
        return Math.toIntExact(next);
    }

    /*
     * Whether the chunk at the offset states the density of the picture in dots to the metre.
     */
    private static boolean stated(PictureBytes read, int offset) {
        return read.holds(offset + CHUNK_TYPE, PHYSICAL) && read.unsigned(offset + CHUNK_DATA + UNIT) == IN_METRES;
    }

    private static Density density(PictureBytes read, int data) {
        return new Density(dpi(read.quad(data)), dpi(read.quad(data + VERTICAL)));
    }

    private static int dpi(long perMetre) {
        long dpi = perMetre * INCH / METRE;
        return dpi == 0 ? Density.UNSTATED.horizontal() : counted(dpi);
    }

    /*
     * Takes a number the picture states as a count of whole pixels or dots, which is never negative,
     * and throws an ArithmeticException naming it when it is too large to count with.
     */
    private static int counted(long number) {
        if (number > Integer.MAX_VALUE) {
            throw new ArithmeticException(Long.toString(number));
        }
        return Math.toIntExact(number);
    }
}
