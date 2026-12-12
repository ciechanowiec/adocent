package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import java.util.Arrays;
import lombok.experimental.UtilityClass;

/**
 * A unit a length of a picture is stated in, and how many inches an amount of it makes.
 *
 * <p>A pixel is a pixel of a screen, of which an inch holds ninety-six, and only whole pixels count.
 * An em is eleven sixty-fourths of an inch. A percentage makes no inches, being relative to the width
 * of the text rather than a length of its own.
 */
enum LengthUnit {

    /**
     * Pixels of a screen.
     */
    PX("px") {

        @Override
        double inches(double amount) {
            return Math.floor(amount) / Inch.PIXELS;
        }
    },

    /**
     * Inches.
     */
    IN("in") {

        @Override
        double inches(double amount) {
            return amount;
        }
    },

    /**
     * Inches, spelled out.
     */
    INCH("inch") {

        @Override
        double inches(double amount) {
            return amount;
        }
    },

    /**
     * Centimetres.
     */
    CM("cm") {

        @Override
        double inches(double amount) {
            return amount * Inch.CENTIMETRE;
        }
    },

    /**
     * Millimetres.
     */
    MM("mm") {

        @Override
        double inches(double amount) {
            return amount * Inch.MILLIMETRE;
        }
    },

    /**
     * Points, of which an inch holds seventy-two.
     */
    PT("pt") {

        @Override
        double inches(double amount) {
            return amount / Inch.POINTS;
        }
    },

    /**
     * Picas, of which an inch holds six.
     */
    PC("pc") {

        @Override
        double inches(double amount) {
            return amount / Inch.PICAS;
        }
    },

    /**
     * Ems.
     */
    EM("em") {

        @Override
        double inches(double amount) {
            return amount * Inch.EM_ELEVENTHS / Inch.EM_PARTS;
        }
    },

    /**
     * A percentage of the width of the text.
     */
    PERCENT("%") {

        @Override
        double inches(double amount) {
            return 0;
        }
    };

    private final String name;

    LengthUnit(String name) {
        this.name = name;
    }

    /**
     * Finds the unit of a name.
     *
     * @param name the name, as a length states it
     * @return the unit
     */
    static LengthUnit named(String name) {
        return Arrays.stream(values()).filter(unit -> unit.name.equals(name)).findFirst().orElseThrow();
    }

    /**
     * Gives how many inches an amount of the unit makes.
     *
     * @param amount the amount
     * @return the inches
     */
    abstract double inches(double amount);

    /**
     * How the units measure against an inch. A centimetre and a millimetre are taken to ten
     * significant digits of an inch.
     */
    @UtilityClass
    private static final class Inch {

        private static final double PIXELS = 96;

        private static final double CENTIMETRE = 0.393_700_787_4;

        private static final double MILLIMETRE = 0.039_370_078_74;

        private static final double POINTS = 72;

        private static final double PICAS = 6;

        private static final double EM_ELEVENTHS = 11;

        private static final double EM_PARTS = 64;
    }
}
