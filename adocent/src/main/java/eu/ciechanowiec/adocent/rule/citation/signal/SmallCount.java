package eu.ciechanowiec.adocent.rule.citation.signal;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * A cardinal group made from units, teens, tens and hundreds, before a larger magnitude.
 *
 * @param words the complete group, never a prefix accepted out of a longer invalid expression
 */
record SmallCount(List<CountWord> words) {

    private static final BigInteger TEN = BigInteger.TEN;

    private static final BigInteger HUNDRED = BigInteger.valueOf(100);

    SmallCount {
        words = List.copyOf(words);
    }

    @Override
    public List<CountWord> words() {
        return List.copyOf(this.words);
    }

    Optional<BigInteger> value() {
        if (this.words().isEmpty()) {
            return Optional.empty();
        }
        int factor = IntStream.range(0, this.words().size())
            .filter(index -> this.words().get(index).kind() == CountWord.Kind.HUNDRED_FACTOR).findFirst().orElse(-1);
        return factor >= 0 ? this.hundreds(factor) : this.unscaled();
    }

    private Optional<BigInteger> unscaled() {
        return this.words().getFirst().kind() == CountWord.Kind.HUNDREDS
            ? this.tail(this.words().getFirst().value(), this.words().subList(1, this.words().size()))
            : simple(this.words());
    }

    private Optional<BigInteger> hundreds(int position) {
        CountWord hundred = this.words().get(position);
        Optional<BigInteger> factor = position == 0 ? Optional.of(BigInteger.ONE)
            : simple(this.words().subList(0, position));
        return factor.flatMap(
            value -> this.tail(value.multiply(hundred.value()), this.words().subList(position + 1, this.words().size()))
        );
    }

    private Optional<BigInteger> tail(BigInteger base, List<CountWord> remaining) {
        if (remaining.isEmpty()) {
            return Optional.of(base);
        }
        List<CountWord> rest = remaining.getFirst().kind() == CountWord.Kind.JOIN
            ? remaining.subList(1, remaining.size()) : remaining;
        return simple(rest).filter(value -> value.compareTo(HUNDRED) < 0).map(base::add);
    }

    private static Optional<BigInteger> simple(List<CountWord> words) {
        if (words.size() == 1) {
            return single(words.getFirst());
        }
        boolean tens = words.size() == 2 && words.getFirst().kind() == CountWord.Kind.TENS;
        return tens && words.getLast().kind() == CountWord.Kind.UNIT
            ? Optional.of(words.getFirst().value().add(words.getLast().value()))
                .filter(_ -> words.getLast().value().signum() > 0 && words.getLast().value().compareTo(TEN) < 0)
            : Optional.empty();
    }

    private static Optional<BigInteger> single(CountWord word) {
        return switch (word.kind()) {
            case UNIT, TEEN, TENS, DIGITS -> Optional.of(word.value());
            case HUNDREDS, HUNDRED_FACTOR, SCALE, JOIN, BOTH, AMBIGUOUS -> Optional.empty();
            case null -> throw new IllegalStateException("Cardinal word has no composition role");
        };
    }
}
