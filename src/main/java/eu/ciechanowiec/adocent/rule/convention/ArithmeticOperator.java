package eu.ciechanowiec.adocent.rule.convention;

import java.util.Optional;

/**
 * One operator of a written calculation and where the operand after it begins.
 *
 * @param symbol the operator as written
 * @param after  the index just past the operator
 */
record ArithmeticOperator(char symbol, int after) {

    private static final char MINUS = 0x2212;

    private static final char DIVISION = 0x00F7;

    /**
     * Applies the operator to the parts on its two sides.
     *
     * <p>A percentage added to or subtracted from a quantity that is not one, as in 50 + 10%, may
     * mean a tenth of the quantity or a tenth of one, so such a sum is not read. A division by zero
     * has no value.
     *
     * @param left  the part before the operator
     * @param right the part after the operator
     * @return the joined part, absent when the operation has no single meaning or no value
     */
    Optional<Operand> apply(Operand left, Operand right) {
        return switch (this.symbol()) {
            case '+' -> sum(left, right, left.value().plus(right.value()));
            case '-', MINUS -> sum(left, right, left.value().minus(right.value()));
            case '/', DIVISION, ':' -> left.value().over(right.value()).map(value -> left.joined(value, right, false));
            default -> Optional.of(left.joined(left.value().times(right.value()), right, false));
        };
    }

    private static Optional<Operand> sum(Operand left, Operand right, ExactNumber value) {
        boolean percentage = left.makeup().percentage();
        return percentage == right.makeup().percentage()
            ? Optional.of(left.joined(value, right, percentage)) : Optional.empty();
    }
}
