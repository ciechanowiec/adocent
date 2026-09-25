package eu.ciechanowiec.adocent.rule.convention;

/**
 * What a part of a written calculation is made of, as far as comparing it with a stated result goes.
 *
 * @param calculated whether the part applies at least one operator
 * @param integral   whether every number in the part is an integer written without a percent sign
 * @param percent    whether any number in the part carries a percent sign
 * @param percentage whether the part is itself a percentage: a percent number, or a sum of them
 */
record OperandMakeup(boolean calculated, boolean integral, boolean percent, boolean percentage) {

    /**
     * Gives the makeup of a part that joins this part and a following one with an operator.
     *
     * @param right      the makeup of the following part
     * @param percentage whether the joined part is a percentage
     * @return the makeup of the joined part
     */
    OperandMakeup joined(OperandMakeup right, boolean percentage) {
        return new OperandMakeup(
            true, this.integral() && right.integral(), this.percent() || right.percent(), percentage
        );
    }
}
