package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The size of a picture in pixels, with the density of its pixels.
 *
 * <p>The size is read from the bytes of the picture, whatever its name says it is: a PNG, a GIF or a
 * JPEG picture by its signature, the name of a PNG picture after its first byte, and anything else as
 * an SVG picture. No two signatures open alike, so the order they are tried in does not matter. A
 * raster picture that is no pixel wide or high shows nothing and stops the conversion, and so does a
 * picture stating a size too large to count in whole pixels.
 *
 * @param width   the width, in pixels
 * @param height  the height, in pixels
 * @param density the density of the pixels
 */
record PictureSize(int width, int height, Density density) {

    /**
     * The size a picture is given when nothing tells its size.
     */
    static final PictureSize UNTOLD = new PictureSize(300, 200, Density.UNSTATED);

    private static final double POINTS = 72;

    private static final List<Map.Entry<Predicate<PictureBytes>, Function<PictureBytes, PictureSize>>> RASTERS = List
        .of(
            Map.entry(read -> read.holds(1, "PNG"), PngSize::of),
            Map.entry(read -> read.holds(0, "GIF8"), GifSize::of),
            Map.entry(JpegSize::opens, JpegSize::of)
        );

    /**
     * Reads the size of a picture.
     *
     * @param bytes the bytes of the picture
     * @param name  the name of the picture, as an error names it
     * @return the size
     * @throws FailedRunException when the bytes hold no PNG, JPEG, GIF or SVG picture, a picture cut
     *                            short, a picture of no pixels or a size too large to count
     */
    static PictureSize of(byte[] bytes, String name) {
        PictureSize size = read(bytes, name);
        if (size.width() < 1 || size.height() < 1) {
            throw new FailedRunException(
                "The picture %s is %d by %d pixels, which shows nothing".formatted(name, size.width(), size.height())
            );
        }
        return size;
    }

    /**
     * Takes a number a picture states as a count of whole pixels or dots.
     *
     * @param number the number, which is never negative
     * @return the number
     * @throws ArithmeticException naming the number when it is too large to count with
     */
    static int counted(long number) {
        if (number > Integer.MAX_VALUE) {
            throw new ArithmeticException(Long.toString(number));
        }
        return (int) number;
    }

    private static PictureSize read(byte[] bytes, String name) {
        PictureBytes read = PictureBytes.big(bytes);
        try {
            return RASTERS.stream().filter(raster -> raster.getKey().test(read)).findFirst()
                .map(raster -> raster.getValue().apply(read)).orElseGet(() -> SvgSize.of(bytes));
        } catch (IndexOutOfBoundsException exception) {
            throw new FailedRunException("The picture %s is cut short".formatted(name), exception);
        } catch (ArithmeticException exception) {
            throw new FailedRunException(
                "The picture %s states the size %s, which is too large to count".formatted(
                    name, exception.getMessage()
                ),
                exception
            );
        } catch (IllegalArgumentException exception) {
            throw new FailedRunException(
                "The picture %s is no PNG, JPEG, GIF or SVG picture: %s".formatted(name, exception.getMessage()),
                exception
            );
        }
    }

    /**
     * Gives the width the picture is drawn at, by its density.
     *
     * @return the width, in points
     */
    double horizontalPoints() {
        return this.width() * POINTS / this.density().horizontal();
    }

    /**
     * Gives the height the picture is drawn at, by its density.
     *
     * @return the height, in points
     */
    double verticalPoints() {
        return this.height() * POINTS / this.density().vertical();
    }

    /**
     * Gives how many times wider than high the picture is, in pixels.
     *
     * @return the ratio of its width to its height
     */
    double ratio() {
        return (double) this.width() / this.height();
    }
}
