package eu.ciechanowiec.adocent.rule.convention;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The calculations one line of wording writes out in full: operands, operators, an equals sign and
 * a stated result.
 *
 * <p>The grammar is the ordinary one, with multiplication and division binding before addition and
 * subtraction and parentheses grouping. A plus sign, a minus sign, a multiplication sign, an
 * asterisk, a middle dot, a slash and a division sign are operators wherever they stand. A hyphen,
 * a lowercase x and a colon are operators only with a space on each side, so dates, ranges,
 * identifiers, times and ratios written without spaces never read as calculations. A hyphen is read
 * as a minus sign only before the first equals sign, because after a stated result it is as often a
 * dash. A sign written hard against an operand negates it.
 *
 * @param edges    the masked wording of one line, with where a calculation on it may begin and end
 * @param notation how the document's language writes a number
 */
record CalculationReading(CalculationEdges edges, NumberNotation notation) {

    private static final Pattern GROUPED = Pattern.compile("\\d \\d");

    private static final char HYPHEN = '-';

    private static final char OPENING = '(';

    private static final SymbolSet ADDITIVE = new SymbolSet(Pattern.compile("[+\\x{2212}]"));

    private static final SymbolSet MULTIPLICATIVE = new SymbolSet(
        Pattern.compile("[*\\x{00D7}\\x{00B7}\\x{22C5}/\\x{00F7}]")
    );

    private static final SymbolSet SPACED_MULTIPLICATIVE = new SymbolSet(Pattern.compile("[x:]"));

    private static final SymbolSet SIGNS = new SymbolSet(Pattern.compile("[\\-\\x{2212}]"));

    /**
     * Reads every calculation the line writes out with an equals sign.
     *
     * @return the calculations, in the order the line writes them
     */
    List<WrittenCalculation> calculations() {
        List<WrittenCalculation> found = new ArrayList<>();
        int at = 0;
        while (at < this.text().length()) {
            Optional<WrittenCalculation> read = this.starts(at) ? this.chain(at) : Optional.empty();
            read.ifPresent(found::add);
            at = read.map(WrittenCalculation::end).orElse(at + 1);
        }
        return List.copyOf(found);
    }

    /**
     * Tells whether a calculation whose sides disagree has another reading whose sides agree.
     *
     * <p>A Polish number grouped with ordinary spaces may also be several numbers, as in a table
     * number written before a quantity. The calculation is then read again with every ordinary space
     * separating numbers, from its first character and from every group it holds, and a reading whose
     * sides agree leaves the calculation unreported.
     *
     * @param calculation a calculation read from this line
     * @return whether another reading of it holds
     */
    boolean holdsOtherwise(WrittenCalculation calculation) {
        if (!this.notation().spaced() || !GROUPED.matcher(calculation.written()).find()) {
            return false;
        }
        CalculationReading separated = new CalculationReading(this.edges(), this.notation().separated());
        char separator = this.notation().separator();
        return IntStream.range(calculation.start(), calculation.end())
            .filter(at -> at == calculation.start() || this.grouped(at))
            .anyMatch(at -> separated.chain(at).filter(read -> read.failure(separator).isEmpty()).isPresent());
    }

    private boolean grouped(int at) {
        return at > 1 && Character.isDigit(this.text().charAt(at)) && this.text().charAt(at - 1) == ' '
            && Character.isDigit(this.text().charAt(at - 2));
    }

    private String text() {
        return this.edges().text();
    }

    private boolean starts(int at) {
        char first = this.text().charAt(at);
        boolean operand = Character.isDigit(first) || first == '(' || SIGNS.holds(first);
        return operand && this.edges().opens(at);
    }

    private Optional<WrittenCalculation> chain(int start) {
        List<Operand> sides = new ArrayList<>();
        Optional<Operand> side = this.sequence(start, true, true);
        while (side.isPresent()) {
            Operand read = side.orElseThrow();
            sides.add(read);
            side = this.equality(read.end()).flatMap(after -> this.sequence(after, true, false));
        }
        return sides.size() > 1 && this.whole(sides) ? Optional.of(
            new WrittenCalculation(
                this.text().substring(start, sides.getLast().end()), start, sides.getLast().end(), sides
            )
        ) : Optional.empty();
    }

    /*
     * A calculation holds an operator, ends where nothing attaches or continues it, and states no
     * result that a word follows.
     */
    private boolean whole(List<Operand> sides) {
        Operand last = sides.getLast();
        boolean calculated = sides.stream().anyMatch(read -> read.makeup().calculated());
        boolean named = last.stated().isPresent() && this.edges().named(last.end());
        return calculated && !named && this.edges().closes(last.end());
    }

    private Optional<Integer> equality(int at) {
        int sign = this.edges().skipped(at);
        boolean written = sign < this.text().length() && this.text().charAt(sign) == '=';
        boolean doubled = written && sign + 1 < this.text().length() && "=<>".indexOf(this.text().charAt(sign + 1))
            >= 0;
        return written && !doubled ? Optional.of(sign + 1) : Optional.empty();
    }

    /*
     * A sum of terms when additive, a product of factors otherwise. Each operator joins the part read
     * so far with the next part, and reading stops before an operator whose operand cannot be read
     * or whose operation has no single value, which the edge check then refuses as a continuation.
     */
    private Optional<Operand> sequence(int at, boolean additive, boolean opening) {
        Optional<Operand> read = this.part(at, additive, opening);
        Optional<Operand> next = read.flatMap(left -> this.extended(left, additive, opening));
        while (next.isPresent()) {
            read = next;
            next = next.flatMap(left -> this.extended(left, additive, opening));
        }
        return read;
    }

    private Optional<Operand> extended(Operand left, boolean additive, boolean opening) {
        return this.operator(left.end(), additive, opening).flatMap(
            operator -> this.part(operator.after(), additive, opening).flatMap(right -> operator.apply(left, right))
        );
    }

    private Optional<Operand> part(int at, boolean additive, boolean opening) {
        return additive ? this.sequence(at, false, opening) : this.factor(at, opening);
    }

    private Optional<ArithmeticOperator> operator(int at, boolean additive, boolean opening) {
        int position = this.edges().skipped(at);
        boolean written = position + 1 < this.text().length() && this.operates(
            position, position > at, additive, opening
        );
        return written ? Optional.of(new ArithmeticOperator(this.text().charAt(position), position + 1)) : Optional
            .empty();
    }

    /*
     * The symbols that operate wherever they stand, and the hyphen, x and colon, which operate only
     * with a space on each side, the hyphen only as a minus sign before the first equals sign.
     */
    private boolean operates(int position, boolean spacedBefore, boolean additive, boolean opening) {
        char symbol = this.text().charAt(position);
        boolean spaced = spacedBefore && CalculationEdges.blank(this.text().charAt(position + 1));
        boolean free = (additive ? ADDITIVE : MULTIPLICATIVE).holds(symbol);
        boolean spacedOperator = spaced && bounded(symbol, additive, opening);
        return free || spacedOperator;
    }

    private static boolean bounded(char symbol, boolean additive, boolean opening) {
        return additive ? opening && symbol == HYPHEN : SPACED_MULTIPLICATIVE.holds(symbol);
    }

    private Optional<Operand> factor(int at, boolean opening) {
        int position = this.edges().skipped(at);
        if (position >= this.text().length()) {
            return Optional.empty();
        }
        char first = this.text().charAt(position);
        return SIGNS.holds(first) ? this.unsigned(position + 1, opening).map(operand -> operand.negated(first))
            : this.unsigned(position, opening);
    }

    private Optional<Operand> unsigned(int at, boolean opening) {
        if (this.opens(at)) {
            return this.sequence(at + 1, true, opening).flatMap(this::enclosed);
        }
        return this.notation().read(this.text(), at);
    }

    private boolean opens(int at) {
        return at < this.text().length() && this.text().charAt(at) == OPENING;
    }

    private Optional<Operand> enclosed(Operand inner) {
        int closing = this.edges().skipped(inner.end());
        boolean closed = closing < this.text().length() && this.text().charAt(closing) == ')'
            && !NumberNotation.attached(this.text(), closing + 1);
        return closed ? Optional.of(inner.enclosed(closing + 1)) : Optional.empty();
    }
}
