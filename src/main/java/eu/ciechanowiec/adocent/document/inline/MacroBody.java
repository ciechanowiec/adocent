package eu.ciechanowiec.adocent.document.inline;

import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The body of one inline macro, read the way Asciidoctor reads it.
 *
 * <p>Asciidoctor ends the body of an inline macro at the first bracket that closes nothing else: a
 * backslash escapes the character after it, and a bracket written directly after a non-space opens a
 * nested macro that runs to its own closing bracket. Walking the body that way is what tells a rule
 * both where the macro really ends and where an author left a bracket that ends it early.
 *
 * @param text  the source fragment the macro is written in
 * @param start the offset into the source fragment just past the opening bracket of the macro
 */
public record MacroBody(String text, int start) {

    /*
     * The two or three plus signs of an unconstrained passthrough may stand anywhere. The single plus
     * sign of a constrained one stands at the edge of a word, with no space inside the pair.
     */
    private static final Pattern PASSTHROUGH = Pattern.compile(
        "(?<!\\\\)(\\+{2,3}).+?\\1|(?<![\\w;:\\\\])\\+(?:\\S|\\S.*?\\S)\\+(?!\\w)",
        Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final int ESCAPED = 2;

    private static final char OPENING = '[';

    private static final char CLOSING = ']';

    private static final char ESCAPE = '\\';

    private static final String ESCAPED_CLOSING = "\\]";

    /**
     * Gives where the macro body ends.
     *
     * @return the offset of the bracket closing the body, or nothing when the body never closes
     */
    public OptionalInt end() {
        int index = this.start();
        while (index < this.text().length() && this.text().charAt(index) != CLOSING) {
            index = this.protectedEnd(index).orElse(this.past(index));
        }
        return index < this.text().length() ? OptionalInt.of(index) : OptionalInt.empty();
    }

    /**
     * Gives where the author left a bracket that ends the macro body early.
     *
     * <p>A macro writes its own opening bracket directly after its target, never after a space, so a
     * space-preceded opening bracket inside a body is text the author meant literally. When the author
     * also closes it literally, Asciidoctor ends the body at that closing bracket instead of the later
     * one the author meant. A literal opening bracket that nothing closes before the body's own
     * closing bracket truncates nothing. Neither does a bracket inside a passthrough written with plus
     * signs, because Asciidoctor sets its content aside before it looks for the end of the macro.
     *
     * @return the offset of that bracket, or nothing when the body holds none
     */
    public OptionalInt bare() {
        int index = this.start();
        while (index < this.text().length() && this.text().charAt(index) != CLOSING) {
            if (this.literal(index)) {
                return this.truncating(index);
            }
            index = this.pastLiteral(index);
        }
        return OptionalInt.empty();
    }

    private OptionalInt protectedEnd(int index) {
        int close = this.text().indexOf("+\"", index + 2);
        return this.text().startsWith("\"+", index) && close >= 0
            ? OptionalInt.of(close + 2) : OptionalInt.empty();
    }

    private boolean literal(int index) {
        return this.text().charAt(index) == OPENING && this.opensNothing(index);
    }

    /*
     * The bracket closing a literal opening bracket is looked for past any macro nested between the
     * two, such as a link whose own text closes with a bracket. An escaped closing bracket is the
     * literal close the author meant, and it truncates nothing.
     */
    private OptionalInt truncating(int index) {
        int close = index + 1;
        while (this.unclosed(close)) {
            if (this.text().startsWith(ESCAPED_CLOSING, close)) {
                return OptionalInt.empty();
            }
            close = this.pastLiteral(close);
        }
        return this.closedTwice(close) ? OptionalInt.of(index) : OptionalInt.empty();
    }

    private boolean closedTwice(int close) {
        return close < this.text().length() && this.laterClose(close + 1);
    }

    private boolean laterClose(int from) {
        int index = from;
        while (this.unclosed(index)) {
            index = this.pastLiteral(index);
        }
        return index < this.text().length();
    }

    private boolean unclosed(int index) {
        return index < this.text().length() && this.text().charAt(index) != CLOSING;
    }

    private boolean opensNothing(int index) {
        return index > 0 && Character.isWhitespace(this.text().charAt(index - 1));
    }

    private int pastLiteral(int index) {
        Matcher passthrough = PASSTHROUGH.matcher(this.text())
            .region(index, this.text().length())
            .useTransparentBounds(true);
        return passthrough.lookingAt() ? passthrough.end() : this.past(index);
    }

    private int past(int index) {
        char read = this.text().charAt(index);
        if (read == ESCAPE) {
            return index + ESCAPED;
        }
        return read == OPENING && !this.opensNothing(index) ? this.matched(index + 1) : index + 1;
    }

    private int matched(int from) {
        int index = from;
        int depth = 1;
        while (index < this.text().length() && depth > 0) {
            depth += this.step(index);
            index += 1;
        }
        return index;
    }

    private int step(int index) {
        char read = this.text().charAt(index);
        if (read == OPENING) {
            return 1;
        }
        return read == CLOSING ? -1 : 0;
    }
}
