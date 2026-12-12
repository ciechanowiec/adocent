package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * A length of a picture is digits and a unit in small letters, which a percentage is relative among.
 */
class PictureLengthTest {

    private static final double POINTS = 72;

    private static final double PICAS_IN_POINTS = 600;

    private static final double EMS_IN_POINTS = 37.125;

    private static final double PIXELS_IN_POINTS = 150;

    private static final int CENTIMETRES_IN_PIXELS = 188;

    private static final int POINTS_IN_PIXELS = 266;

    private static final int PIXELS = 320;

    private static final double UNITS = 12_700;

    private static final double HALVES = 2.5;

    /*
     * A centimetre and a millimetre are taken to ten significant digits of an inch, so 2.54 centimetres
     * come to just under an inch, which a drawing rounds down.
     */
    private static final long INCH_ROUNDED_DOWN = 914_399;

    @Test
    void readsDigitsWithAFractionAndAUnitOrNoneWhichCountsPixels() {
        assertEquals(Optional.of(new PictureLength(HALVES, LengthUnit.IN)), PictureLength.parsed("2.5in"));
        assertEquals(Optional.of(new PictureLength(2, LengthUnit.INCH)), PictureLength.parsed("2inch"));
        assertEquals(Optional.of(new PictureLength(PIXELS, LengthUnit.PX)), PictureLength.parsed("320"));
    }

    @Test
    void readsNoLengthWithASignASpaceACapitalOrAStrayPoint() {
        List.of("-5", "+5", " 3in", "3in ", "3IN", ".5in", "5.in", "2..5in", "2in;", "1e2", "3ex", "")
            .forEach(value -> assertEquals(Optional.empty(), PictureLength.parsed(value), value));
    }

    @Test
    void tellsAPercentageApartFromAnAbsoluteLength() {
        assertTrue(PictureLength.parsed("50%").orElseThrow().relative());
        assertFalse(PictureLength.parsed("50pc").orElseThrow().relative());
    }

    @Test
    void measuresEveryUnitInPoints() {
        assertEquals(POINTS, PictureLength.parsed("1in").orElseThrow().points());
        assertEquals(POINTS, PictureLength.parsed("72pt").orElseThrow().points());
        assertEquals(PICAS_IN_POINTS, PictureLength.parsed("50pc").orElseThrow().points());
        assertEquals(EMS_IN_POINTS, PictureLength.parsed("3em").orElseThrow().points());
        assertEquals(PIXELS_IN_POINTS, PictureLength.parsed("200.9px").orElseThrow().points());
        assertEquals(INCH_ROUNDED_DOWN, units("2.54cm"));
        assertEquals(INCH_ROUNDED_DOWN, units("25.4mm"));
    }

    @Test
    void measuresEveryUnitInWholePixelsOfAScreenRoundedDown() {
        assertEquals(CENTIMETRES_IN_PIXELS, PictureLength.parsed("5cm").orElseThrow().pixels());
        assertEquals(POINTS_IN_PIXELS, PictureLength.parsed("200pt").orElseThrow().pixels());
        assertEquals(PIXELS, PictureLength.parsed("320.9").orElseThrow().pixels());
    }

    @Test
    void makesNoInchesOfAPercentage() {
        assertEquals(0, LengthUnit.PERCENT.inches(PICAS_IN_POINTS));
    }

    private static long units(String length) {
        return (long) Math.floor(PictureLength.parsed(length).orElseThrow().points() * UNITS);
    }
}
