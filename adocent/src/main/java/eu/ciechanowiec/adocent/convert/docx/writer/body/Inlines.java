package eu.ciechanowiec.adocent.convert.docx.writer.body;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The running text of one paragraph, heading or other piece of text, as a sequence of inlines.
 *
 * <p>Text read in pieces is put together the way a reader reads it as one: where two pieces meet,
 * two spaces count as one, a line end beside a space counts as the line end, a space beside a line
 * break is swallowed by the break, adjacent characters are one piece of characters, and two
 * stretches of the same formatting are one stretch. Nothing is put together anywhere but where two
 * pieces meet.
 *
 * @param items the inlines, in order
 */
public record Inlines(List<Inline> items) {

    /**
     * Copies the inlines so that the sequence holds what it was given and nothing reaches them after.
     */
    public Inlines {
        items = List.copyOf(items);
    }

    /**
     * Gives running text that holds nothing.
     *
     * @return the empty sequence
     */
    public static Inlines empty() {
        return new Inlines(List.of());
    }

    /**
     * Gives running text that consists of one inline.
     *
     * @param inline the inline
     * @return the sequence holding it
     */
    public static Inlines of(Inline inline) {
        return new Inlines(List.of(inline));
    }

    /**
     * Puts running text after this one, joining the two where they meet.
     *
     * @param following the running text that follows
     * @return the two, as one
     */
    public Inlines plus(Inlines following) {
        if (this.items().isEmpty() || following.items().isEmpty()) {
            return this.items().isEmpty() ? following : this;
        }
        List<Inline> joined = new ArrayList<>(this.items().subList(0, this.items().size() - 1));
        joined.addAll(Junction.joined(this.items().getLast(), following.items().getFirst()));
        joined.addAll(following.items().subList(1, following.items().size()));
        return new Inlines(joined);
    }

    /**
     * Takes the spaces and line ends off both ends of the running text.
     *
     * @return the running text without them
     */
    public Inlines trimmed() {
        Predicate<Inline> gap = Junction::gap;
        List<Inline> leading = this.items().stream().dropWhile(gap).toList();
        List<Inline> reversed = new ArrayList<>(leading.reversed()).stream().dropWhile(gap).toList();
        return new Inlines(reversed.reversed());
    }

    /**
     * Tells whether the running text holds nothing.
     *
     * @return whether it holds no inline
     */
    public boolean isEmpty() {
        return this.items().isEmpty();
    }

    /**
     * Gives the running text as plain text.
     *
     * @return the text, without any formatting
     */
    public String text() {
        return this.items().stream().map(Inline::text).collect(Collectors.joining());
    }
}
