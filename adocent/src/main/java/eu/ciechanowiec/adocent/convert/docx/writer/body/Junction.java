package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.look.Formatting;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import lombok.experimental.UtilityClass;

/**
 * The place where two pieces of running text meet, and what they become there.
 *
 * <p>Two spaces become one space, a space and a line end become the line end, a space and a line
 * break become the line break, two runs of characters become one, and two stretches of the same
 * formatting become one stretch whose texts meet in turn. Any other two inlines stay two.
 */
@UtilityClass
final class Junction {

    private static final List<BiFunction<Inline, Inline, Optional<Inline>>> RULES = List.of(
        Junction::spaces, Junction::breaks, Junction::characters, Junction::formatting
    );

    /**
     * Puts two inlines that meet together.
     *
     * @param left  the inline that comes first
     * @param right the inline that follows it
     * @return the one inline the two become, or the two of them where they stay two
     */
    static List<Inline> joined(Inline left, Inline right) {
        return RULES.stream().flatMap(rule -> rule.apply(left, right).stream()).findFirst()
            .map(List::of).orElseGet(() -> List.of(left, right));
    }

    /**
     * Tells whether an inline is a space or a line end, which text is trimmed of at its ends.
     *
     * @param inline the inline
     * @return whether it is a space or a line end
     */
    static boolean gap(Inline inline) {
        return inline instanceof Space || inline instanceof SoftBreak;
    }

    private static Optional<Inline> spaces(Inline left, Inline right) {
        return gap(left) && gap(right) ? Optional.of(space(left, right)) : Optional.empty();
    }

    private static Inline space(Inline left, Inline right) {
        return left instanceof Space && right instanceof Space ? left : new SoftBreak();
    }

    private static Optional<Inline> breaks(Inline left, Inline right) {
        boolean before = gap(left) && right instanceof LineBreak;
        boolean after = left instanceof LineBreak && gap(right);
        return before || after ? Optional.of(new LineBreak()) : Optional.empty();
    }

    private static Optional<Inline> characters(Inline left, Inline right) {
        return left instanceof Characters first && right instanceof Characters second
            ? Optional.of(first.joined(second)) : Optional.empty();
    }

    private static Optional<Inline> formatting(Inline left, Inline right) {
        return left instanceof Formatted(Formatting kind, Inlines first)
            && right instanceof Formatted(Formatting other, Inlines second) && kind == other
                ? Optional.of(new Formatted(kind, first.plus(second))) : Optional.empty();
    }
}
