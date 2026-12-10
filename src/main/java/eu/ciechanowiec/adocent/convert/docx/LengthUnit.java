package eu.ciechanowiec.adocent.convert.docx;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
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
    PX("px", amount -> Math.floor(amount) / Inch.PIXELS),

    /**
     * Inches.
     */
    IN("in", amount -> amount),

    /**
     * Inches, spelled out.
     */
    INCH("inch", amount -> amount),

    /**
     * Centimetres.
     */
    CM("cm", amount -> amount * Inch.CENTIMETRE),

    /**
     * Millimetres.
     */
    MM("mm", amount -> amount * Inch.MILLIMETRE),

    /**
     * Points, of which an inch holds seventy-two.
     */
    PT("pt", amount -> amount / Inch.POINTS),

    /**
     * Picas, of which an inch holds six.
     */
    PC("pc", amount -> amount / Inch.PICAS),

    /**
     * Ems.
     */
    EM("em", amount -> amount * Inch.EM_ELEVENTHS / Inch.EM_PARTS),

    /**
     * A percentage of the width of the text.
     */
    PERCENT("%", _ -> 0);

    private final String name;

    private final DoubleUnaryOperator inches;

    LengthUnit(String name, DoubleUnaryOperator inches) {
        this.name = name;
        this.inches = inches;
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
    double inches(double amount) {
        return this.inches.applyAsDouble(amount);
    }

    /**
     * How the units measure against an inch. A centimetre and a millimetre are taken to ten
     * significant digits of an inch.
     */
    @UtilityClass
    private static final class Inch {

        private static final double PIXELS = 96;

        private static final double CENTIMETRE = 0.3937007874;

        private static final double MILLIMETRE = 0.03937007874;

        private static final double POINTS = 72;

        private static final double PICAS = 6;

        private static final double EM_ELEVENTHS = 11;

        private static final double EM_PARTS = 64;
    }
}
