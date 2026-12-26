package eu.ciechanowiec.adocent.rule.citation.signal;

import java.math.BigInteger;

/**
 * A language's numeric lexeme and its role in a complete cardinal expression.
 *
 * @param value      the nonnegative integer contributed by the lexeme
 * @param kind       the composition role, including the distinct both scope
 * @param standalone whether a magnitude can mean one of itself without a coefficient
 */
record CountWord(BigInteger value, Kind kind, boolean standalone) {

    enum Kind {

        UNIT,
        TEEN,
        TENS,
        HUNDREDS,
        HUNDRED_FACTOR,
        SCALE,
        DIGITS,
        JOIN,
        BOTH,
        AMBIGUOUS
    }
}
