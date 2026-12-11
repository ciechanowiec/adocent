package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.message.ConventionNumberMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * A rational number held exactly, as a reduced fraction with a positive denominator.
 *
 * <p>A written calculation is checked against the result it states, and a result is stated to a
 * number of decimal places. Holding the calculated value exactly is what keeps that comparison free
 * of the rounding a binary floating-point value would add of its own.
 *
 * @param numerator   the numerator, carrying the sign
 * @param denominator the denominator, always positive
 */
record ExactNumber(BigInteger numerator, BigInteger denominator) {

    private static final int SHOWN_PLACES = 6;

    private static final BigInteger HUNDRED = BigInteger.valueOf(100);

    /**
     * Reduces the fraction and moves its sign to the numerator.
     */
    ExactNumber {
        BigInteger divisor = numerator.gcd(denominator);
        BigInteger sign = BigInteger.valueOf(denominator.signum());
        numerator = numerator.divide(divisor).multiply(sign);
        denominator = denominator.divide(divisor).abs();
    }

    /**
     * Adds another number to this one.
     *
     * @param other the addend
     * @return the sum
     */
    ExactNumber plus(ExactNumber other) {
        return new ExactNumber(
            this.numerator().multiply(other.denominator()).add(other.numerator().multiply(this.denominator())),
            this.denominator().multiply(other.denominator())
        );
    }

    /**
     * Subtracts another number from this one.
     *
     * @param other the subtrahend
     * @return the difference
     */
    ExactNumber minus(ExactNumber other) {
        return this.plus(other.negated());
    }

    /**
     * Multiplies this number by another.
     *
     * @param other the multiplier
     * @return the product
     */
    ExactNumber times(ExactNumber other) {
        return new ExactNumber(
            this.numerator().multiply(other.numerator()), this.denominator().multiply(other.denominator())
        );
    }

    /**
     * Divides the number by another.
     *
     * @param other the divisor
     * @return the quotient, absent when the divisor is zero
     */
    Optional<ExactNumber> over(ExactNumber other) {
        return other.numerator().signum() == 0 ? Optional.empty() : Optional.of(
            new ExactNumber(
                this.numerator().multiply(other.denominator()), this.denominator().multiply(other.numerator())
            )
        );
    }

    /**
     * Gives the number with its sign reversed.
     *
     * @return the negated number
     */
    ExactNumber negated() {
        return new ExactNumber(this.numerator().negate(), this.denominator());
    }

    /**
     * Gives the hundredth part of the number, which is what a number written with a percent sign is.
     *
     * @return the number divided by one hundred
     */
    ExactNumber hundredth() {
        return new ExactNumber(this.numerator(), this.denominator().multiply(HUNDRED));
    }

    /**
     * Tells whether a number stated to some decimal places is one of the two numbers with that many
     * places that bracket this one.
     *
     * <p>Those two numbers are what every common rounding rule gives, whether it rounds to the
     * nearest, to the even neighbour, towards zero or away from it. A number this one equals at that
     * many places brackets it alone, so only an exact statement of it holds.
     *
     * @param stated the stated number
     * @param places the decimal places the stated number is written to
     * @return whether the stated number lies closer to this one than one unit of its last place
     */
    boolean brackets(ExactNumber stated, int places) {
        ExactNumber difference = this.minus(stated);
        return difference.numerator().abs().multiply(BigInteger.TEN.pow(places))
            .compareTo(difference.denominator()) < 0;
    }

    /**
     * Writes the number for a reader, exactly where six decimal places hold it and approximately
     * otherwise.
     *
     * @param notation the number notation of the document's language, which also words an approximation
     * @return the number as a reader reads it
     */
    String written(NumberNotation notation) {
        char separator = notation.separator();
        BigDecimal divisor = new BigDecimal(this.denominator());
        BigDecimal shown = new BigDecimal(this.numerator()).divide(divisor, SHOWN_PLACES, RoundingMode.HALF_UP);
        String digits = shown.stripTrailingZeros().toPlainString().replace('.', separator);
        boolean exact = shown.multiply(divisor).compareTo(new BigDecimal(this.numerator())) == 0;
        return exact ? digits : WordingCatalog.carried().formatted(
            ConventionNumberMessage.APPROXIMATE, notation.language(), digits
        );
    }
}
