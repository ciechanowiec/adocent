package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import java.util.Optional;
import java.util.Set;
import lombok.experimental.UtilityClass;

/**
 * The size of a JPEG picture.
 *
 * <p>The size is the one its frame header states. The density is the one its Exif data states, where
 * it states one, and otherwise the one its JFIF header states, in dots to the inch or in dots to the
 * centimetre taken as whole dots to the inch rounded down. A density stated as a mere ratio, or one
 * that comes to no dot at all, is no density. The segments are read up to the start of the scan, which
 * every one of them stands before, and a byte that is no marker where a segment should start is a
 * picture whose segments are corrupt.
 */
@UtilityClass
final class JpegSize {

    private static final int MARKER = 0xFF;

    private static final int FIRST_SEGMENT = 2;

    private static final int START = 0xD8;

    private static final int SEGMENT_LENGTH = 2;

    private static final int SEGMENT_DATA = 4;

    private static final int SCAN = 0xDA;

    private static final int JFIF = 0xE0;

    private static final int EXIF = 0xE1;

    private static final int FIRST_FRAME = 0xC0;

    private static final int LAST_FRAME = 0xCF;

    private static final int HUFFMAN_TABLES = 0xC4;

    private static final int EXTENSION = 0xC8;

    private static final int ARITHMETIC_CONDITIONING = 0xCC;

    /*
     * The markers among the frame markers that start no frame.
     */
    private static final Set<Integer> NO_FRAMES = Set.of(HUFFMAN_TABLES, EXTENSION, ARITHMETIC_CONDITIONING);

    private static final int FRAME_HEIGHT = 1;

    private static final int FRAME_WIDTH = 3;

    private static final int UNITS = 7;

    private static final int HORIZONTAL_DENSITY = 8;

    private static final int VERTICAL_DENSITY = 10;

    private static final int INCH = 1;

    private static final int CENTIMETRE = 2;

    private static final double CENTIMETRES_TO_THE_INCH = 2.54;

    /**
     * Tells whether bytes open with the marker that starts every JPEG picture.
     *
     * @param read the bytes
     * @return whether they open a JPEG picture
     */
    static boolean opens(PictureBytes read) {
        return read.length() >= FIRST_SEGMENT && read.unsigned(0) == MARKER && read.unsigned(1) == START;
    }

    /**
     * Reads the size of a JPEG picture.
     *
     * @param read the bytes of the picture
     * @return the size
     * @throws IllegalArgumentException when the picture states no frame before its scan, or a byte that
     *                                  is no marker stands where a segment should start
     */
    static PictureSize of(PictureBytes read) {
        Segments segments = new Segments(Optional.empty(), Optional.empty(), Optional.empty());
        int offset = FIRST_SEGMENT;
        while (marker(read, offset) != SCAN) {
            segments = segments.read(read, read.unsigned(offset + 1), offset + SEGMENT_DATA);
            offset += SEGMENT_LENGTH + read.pair(offset + SEGMENT_LENGTH);
        }
        PictureSize found = segments.frame()
            .orElseThrow(() -> new IllegalArgumentException("no JPEG frame states its size"));
        return new PictureSize(
            found.width(), found.height(), segments.exif().orElse(segments.jfif().orElse(Density.UNSTATED))
        );
    }

    private static int marker(PictureBytes read, int offset) {
        if (read.unsigned(offset) != MARKER) {
            throw new IllegalArgumentException("a byte that is no JPEG marker stands where a segment should start");
        }
        return read.unsigned(offset + 1);
    }

    /*
     * What the segments read so far state: the first frame, and the first density of each kind.
     */
    private record Segments(Optional<PictureSize> frame, Optional<Density> jfif, Optional<Density> exif) {

        Segments read(PictureBytes read, int kind, int data) {
            return new Segments(
                this.frame().or(() -> frameOf(read, kind, data)),
                kind == JFIF && read.holds(data, "JFIF\0") ? this.jfif().or(() -> densityOf(read, data)) : this.jfif(),
                kind == EXIF && read.holds(data, "Exif\0\0") ? this.exif().or(() -> ExifDensity.of(read, data))
                    : this.exif()
            );
        }

        private static Optional<PictureSize> frameOf(PictureBytes read, int kind, int data) {
            boolean marked = kind >= FIRST_FRAME && kind <= LAST_FRAME;
            return marked && !NO_FRAMES.contains(kind) ? Optional.of(
                new PictureSize(read.pair(data + FRAME_WIDTH), read.pair(data + FRAME_HEIGHT), Density.UNSTATED)
            ) : Optional.empty();
        }

        private static Optional<Density> densityOf(PictureBytes read, int data) {
            int units = read.unsigned(data + UNITS);
            int horizontal = read.pair(data + HORIZONTAL_DENSITY);
            int vertical = read.pair(data + VERTICAL_DENSITY);
            boolean stated = horizontal > 0 && vertical > 0;
            boolean measured = units == INCH || units == CENTIMETRE;
            if (!stated || !measured) {
                return Optional.empty();
            }
            return Optional.of(new Density(dpi(horizontal, units), dpi(vertical, units)));
        }

        private static int dpi(int density, int units) {
            return units == INCH ? density : (int) Math.floor(density * CENTIMETRES_TO_THE_INCH);
        }
    }
}
