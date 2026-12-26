package eu.ciechanowiec.adocent.rule.citation.signal;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Complete cardinal groups with descending magnitudes and arbitrary-precision integer arithmetic.
 *
 * @param words all the words of the expression in one language
 */
record CountExpression(List<CountWord> words) {

    CountExpression {
        words = List.copyOf(words);
    }

    @Override
    public List<CountWord> words() {
        return List.copyOf(this.words);
    }

    Optional<BigInteger> value() {
        int scale = IntStream.range(0, this.words().size())
            .filter(index -> this.words().get(index).kind() == CountWord.Kind.SCALE).findFirst().orElse(-1);
        return scale < 0 ? new SmallCount(this.words()).value() : this.scaled(scale);
    }

    private Optional<BigInteger> scaled(int position) {
        CountWord scale = this.words().get(position);
        Optional<BigInteger> coefficient = position == 0 ? implicit(scale)
            : new SmallCount(this.words().subList(0, position)).value();
        List<CountWord> tail = this.words().subList(position + 1, this.words().size());
        Optional<BigInteger> remainder = tail.isEmpty() ? Optional.of(BigInteger.ZERO)
            : this.remainder(tail).filter(value -> value.compareTo(scale.value()) < 0);
        return coefficient.flatMap(amount -> remainder.map(rest -> amount.multiply(scale.value()).add(rest)));
    }

    private Optional<BigInteger> remainder(List<CountWord> tail) {
        List<CountWord> rest = tail.getFirst().kind() == CountWord.Kind.JOIN
            ? tail.subList(1, tail.size()) : tail;
        return new CountExpression(rest).value();
    }

    private static Optional<BigInteger> implicit(CountWord scale) {
        return scale.standalone() ? Optional.of(BigInteger.ONE) : Optional.empty();
    }
}
