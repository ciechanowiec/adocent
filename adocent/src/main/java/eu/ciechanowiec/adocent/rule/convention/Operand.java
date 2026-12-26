package eu.ciechanowiec.adocent.rule.convention;

import java.util.Optional;

/**
 * One part of a written calculation that has been read, with its exact value and where it ends.
 *
 * <p>A part is a single stated number, a parenthesized calculation, or several parts joined by
 * operators. Only a single stated number keeps the number as written, because only such a part
 * states a result to a number of decimal places.
 *
 * @param value  the exact value of the part
 * @param end    the index just past the last character of the part
 * @param stated the number as written, present only when the part is a single number
 * @param makeup what the part is made of
 */
record Operand(ExactNumber value, int end, Optional<StatedNumber> stated, OperandMakeup makeup) {

    /**
     * Gives the same part with a sign before it.
     *
     * @param sign the sign character
     * @return the negated part, keeping a single number as written with its sign
     */
    Operand negated(char sign) {
        return new Operand(
            this.value().negated(), this.end(), this.stated().map(number -> number.negated(sign)), this.makeup()
        );
    }

    /**
     * Gives the same part enclosed in parentheses, which no longer states a number as written.
     *
     * @param end the index just past the closing parenthesis
     * @return the enclosed part
     */
    Operand enclosed(int end) {
        return new Operand(this.value(), end, Optional.empty(), this.makeup());
    }

    /**
     * Joins this part and a following part with an operator.
     *
     * @param value      the exact value the operator gives
     * @param right      the following part
     * @param percentage whether the joined part is a percentage
     * @return the joined part, ending where the following part ends
     */
    Operand joined(ExactNumber value, Operand right, boolean percentage) {
        return new Operand(
            value, right.end(), Optional.empty(), this.makeup().joined(right.makeup(), percentage)
        );
    }
}
