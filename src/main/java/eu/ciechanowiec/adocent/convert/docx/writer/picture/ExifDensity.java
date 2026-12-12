package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * The density the Exif data of a JPEG picture states.
 *
 * <p>The density is read from the resolutions and the resolution unit of the first image directory.
 * It counts only when the unit is the inch and both resolutions are whole numbers of dots stated as
 * such, a numerator over a denominator of one, and none of them is zero. Any other statement of
 * resolution is no density, and the density of the picture comes from elsewhere. So is Exif data that
 * points past its own end or at a place no number can reach, as Pandoc read it: the data is
 * malformed, but the frame of the picture still states its size.
 */
@UtilityClass
final class ExifDensity {

    private static final int HEADER = 6;

    private static final int DIRECTORY = 4;

    private static final int ENTRIES = 2;

    private static final int ENTRY = 12;

    private static final int VALUE = 8;

    private static final int DENOMINATOR = 4;

    private static final int HORIZONTAL = 0x011A;

    private static final int VERTICAL = 0x011B;

    private static final int UNIT = 0x0128;

    private static final long INCH = 2;

    /**
     * Reads the density the Exif data of a picture states.
     *
     * @param bytes the bytes of the picture
     * @param data  where the Exif data starts, at its identifier
     * @return the density, or nothing when the data states none that counts
     */
    static Optional<Density> of(PictureBytes bytes, int data) {
        try {
            return stated(bytes, data);
        } catch (IndexOutOfBoundsException | ArithmeticException _) {
            return Optional.empty();
        }
    }

    private static Optional<Density> stated(PictureBytes bytes, int data) {
        int tiff = data + HEADER;
        ByteOrder order = bytes.holds(tiff, "II") ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        PictureBytes read = bytes.ordered(order);
        int directory = tiff + Math.toIntExact(read.quad(tiff + DIRECTORY));
        Map<Integer, Integer> entries = new HashMap<>();
        for (int index = 0; index < read.pair(directory); index++) {
            int entry = directory + ENTRIES + index * ENTRY;
            entries.put(read.pair(entry), entry + VALUE);
        }
        Optional<Long> unit = Optional.ofNullable(entries.get(UNIT)).map(value -> (long) read.pair(value));
        Optional<Integer> horizontal = whole(read, tiff, entries, HORIZONTAL);
        Optional<Integer> vertical = whole(read, tiff, entries, VERTICAL);
        return unit.filter(stated -> stated == INCH).flatMap(_ -> horizontal)
            .flatMap(across -> vertical.map(down -> new Density(across, down)));
    }

    private static Optional<Integer> whole(PictureBytes read, int tiff, Map<Integer, Integer> entries, int tag) {
        return Optional.ofNullable(entries.get(tag)).map(place -> tiff + Math.toIntExact(read.quad(place)))
            .filter(rational -> read.quad(rational + DENOMINATOR) == 1)
            .map(rational -> Math.toIntExact(read.quad(rational))).filter(dots -> dots > 0);
    }
}
