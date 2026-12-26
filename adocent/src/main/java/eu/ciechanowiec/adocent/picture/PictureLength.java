package eu.ciechanowiec.adocent.picture;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A length a document or a picture states for the size of a picture, such as 3in or 50%.
 *
 * <p>A length is digits, with a fraction after a point if any, followed by a unit in small letters or
 * by none, which counts pixels. Anything else, a sign or a space among it, is no length the writer
 * reads. A percentage is relative to the width of the text, and every other length is absolute.
 *
 * @param amount the number the length states
 * @param unit   the unit it states the number in
 */
public record PictureLength(double amount, LengthUnit unit) {

    private static final Pattern FORM = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)(px|inch|in|cm|mm|pt|pc|em|%)?");

    private static final double POINTS = 72;

    private static final double SCREEN = 96;

    /**
     * Reads a length.
     *
     * @param value the length, as stated
     * @return the length, or nothing when the value is no length the writer reads
     */
    public static Optional<PictureLength> parsed(String value) {
        Matcher form = FORM.matcher(value);
        if (!form.matches()) {
            return Optional.empty();
        }
        LengthUnit unit = Optional.ofNullable(form.group(2)).map(LengthUnit::named).orElse(LengthUnit.PX);
        return Optional.of(new PictureLength(Double.parseDouble(form.group(1)), unit));
    }

    /**
     * Tells whether the length is a percentage of the width of the text.
     *
     * @return whether it is relative
     */
    public boolean relative() {
        return this.unit() == LengthUnit.PERCENT;
    }

    /**
     * Gives an absolute length in points.
     *
     * @return the length, in points
     */
    public double points() {
        return this.unit() == LengthUnit.PT ? this.amount() : this.unit().inches(this.amount()) * POINTS;
    }

    /**
     * Gives an absolute length in whole pixels of a screen, rounded down.
     *
     * @return the length, in pixels, however many there are
     */
    public double pixels() {
        return Math.floor(this.unit() == LengthUnit.PX ? this.amount() : this.unit().inches(this.amount()) * SCREEN);
    }
}
