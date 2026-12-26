package eu.ciechanowiec.adocent.rule.convention;

import java.util.Optional;

/**
 * One number exactly as a document writes it: its value, its decimal places and its percent sign.
 *
 * <p>The value is the number as written, so a stated 15% holds the value fifteen. The percent sign
 * is kept apart, because a percent result may be read either as its hundredth or, after a written
 * multiplication by one hundred, as the number itself.
 *
 * @param written the characters the document writes the number with
 * @param value   the number as written, without the percent sign applied
 * @param places  how many decimal places the number is written to
 * @param percent whether the number carries a percent sign
 */
record StatedNumber(String written, ExactNumber value, int places, boolean percent) {

    private static final int PERCENT_PLACES = 2;

    /**
     * Gives the value the number stands for inside a calculation.
     *
     * @return the value, divided by one hundred when the number carries a percent sign
     */
    ExactNumber operand() {
        return this.percent() ? this.value().hundredth() : this.value();
    }

    /**
     * Gives the part of a calculation this number makes on its own.
     *
     * @param end the index just past the number
     * @return the part, holding the value the number stands for inside a calculation
     */
    Operand at(int end) {
        return new Operand(
            this.operand(), end, Optional.of(this),
            new OperandMakeup(false, this.places() == 0 && !this.percent(), this.percent(), this.percent())
        );
    }

    /**
     * Gives the same number written with a sign before it.
     *
     * @param sign the sign character written before the number
     * @return the negated number, written with the sign
     */
    StatedNumber negated(char sign) {
        return new StatedNumber(sign + this.written(), this.value().negated(), this.places(), this.percent());
    }

    /**
     * Tells whether the number states a calculated value correctly to the places it is written to.
     *
     * @param calculated        the exact value of the written calculation
     * @param percentOperations whether an operand of that calculation carries a percent sign
     * @return whether the number is one of the values the calculation rounds to at those places
     */
    boolean states(ExactNumber calculated, boolean percentOperations) {
        if (!this.percent()) {
            return calculated.brackets(this.value(), this.places());
        }
        boolean fraction = calculated.brackets(this.value().hundredth(), this.places() + PERCENT_PLACES);
        boolean multiplied = !percentOperations && calculated.brackets(this.value(), this.places());
        return fraction || multiplied;
    }
}
