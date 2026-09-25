package eu.ciechanowiec.adocent.rule.convention;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * One calculation a line writes out, as the sides its equals signs separate.
 *
 * <p>Each side is compared with the next. A calculated side and a stated number hold when the
 * number is one of the two numbers with its decimal places that bracket the calculated value. Two
 * calculated sides are compared exactly, and only when every number on both is an integer written
 * without a percent sign, because a side holding decimals may have been calculated from rounded
 * values. Two stated numbers are not compared: neither is a calculation.
 *
 * @param written the calculation as the line writes it
 * @param start   the index of its first character
 * @param end     the index just past its last character
 * @param sides   the sides its equals signs separate, in order
 */
record WrittenCalculation(String written, int start, int end, List<Operand> sides) {

    /**
     * Copies the sides so that the calculation stays the calculation it was read as.
     */
    WrittenCalculation {
        sides = List.copyOf(sides);
    }

    /**
     * Gives what is wrong with the first pair of neighbouring sides that do not agree.
     *
     * @param separator the decimal separator of the document's language
     * @return the message for that pair, absent when every compared pair agrees
     */
    Optional<String> failure(char separator) {
        return IntStream.range(1, this.sides().size())
            .mapToObj(index -> this.pair(this.sides().get(index - 1), this.sides().get(index), separator))
            .flatMap(Optional::stream)
            .findFirst();
    }

    private Optional<String> pair(Operand left, Operand right, char separator) {
        if (left.stated().isPresent() && right.stated().isPresent()) {
            return Optional.empty();
        }
        return left.stated().or(right::stated)
            .map(number -> this.stated(number, left.stated().isPresent() ? right : left, separator))
            .orElseGet(() -> this.equated(left, right, separator));
    }

    private Optional<String> stated(StatedNumber number, Operand calculated, char separator) {
        return number.states(calculated.value(), calculated.makeup().percent()) ? Optional.empty()
            : Optional.of(
                "'%s' states %s, but the written calculation gives %s".formatted(
                    this.written(), number.written(), calculated.value().written(separator)
                )
            );
    }

    private Optional<String> equated(Operand left, Operand right, char separator) {
        boolean integral = left.makeup().integral() && right.makeup().integral();
        return integral && !left.value().equals(right.value()) ? Optional.of(
            "'%s' equates calculations that give %s and %s".formatted(
                this.written(), left.value().written(separator), right.value().written(separator)
            )
        ) : Optional.empty();
    }
}
