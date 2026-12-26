package eu.ciechanowiec.adocent.conformance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The places where a regular expression reads a word in ASCII alone.
 *
 * <p>Since Java 19 a word boundary and a word character recognize an ASCII word only, unless the
 * expression reads Unicode character classes. A Polish letter such as {@code ł} then counts as
 * punctuation, so a boundary falls inside the word {@code było}. Each word boundary, non-boundary,
 * word character and non-word character is read against the flags in force where it is written:
 * the flags the walk starts from, a flag set written into the expression, and a group carrying flags
 * of its own, which keeps them to itself. A quoted stretch and an escaped backslash read nothing.
 *
 * <p>An expression can be a fragment of a larger one, so a bracket closing a group the fragment never
 * opened leaves the flags of the fragment as they stood.
 *
 * @param expression     the expression, or a fragment of one, as the pattern compiler reads it
 * @param unicodeAtStart whether Unicode character classes are in force where the expression starts
 */
record AsciiWordReads(String expression, boolean unicodeAtStart) {

    private static final Set<String> WORD_CONSTRUCTS = Set.of("b", "B", "w", "W");

    private static final String QUOTE = "Q";

    private static final String QUOTE_END = "\\E";

    private static final int ESCAPED = 2;

    private static final char ESCAPE = '\\';

    private static final char CLASS_OPENING = '[';

    private static final char CLASS_CLOSING = ']';

    private static final char NEGATION = '^';

    private static final char GROUP_OPENING = '(';

    private static final char GROUP_CLOSING = ')';

    private static final String SCOPED = ":";

    private static final String FLAGS_END = "end";

    private static final String UNICODE_FLAG = "U";

    private static final Pattern FLAGS = Pattern.compile(
        "\\(\\?(?<enabled>[a-zA-Z]*)(?<disabled>(?:-[a-zA-Z]*)?)(?<end>[:)])"
    );

    /**
     * Reads a compiled pattern from the flags it was compiled with.
     *
     * <p>A pattern reports the flags in force at the end of its expression, which are the flags it
     * was compiled with unless a flag set outside every group changed them. Where one does, the flags
     * it was compiled with cannot be recovered, and the walk assumes ASCII, which can only report more.
     *
     * @param pattern the compiled pattern
     * @return the reading of its expression
     */
    static AsciiWordReads of(Pattern pattern) {
        boolean reported = (pattern.flags() & Pattern.UNICODE_CHARACTER_CLASS) != 0;
        boolean changed = new AsciiWordReads(pattern.pattern(), false).unicodeAtEnd()
            == new AsciiWordReads(pattern.pattern(), true).unicodeAtEnd();
        return new AsciiWordReads(pattern.pattern(), reported && !changed);
    }

    /**
     * Gives the offsets of every word construct read in ASCII alone.
     *
     * @return the offsets of the backslashes that open those constructs, in expression order
     */
    List<Integer> offsets() {
        List<Integer> found = new ArrayList<>();
        this.walked(found);
        return List.copyOf(found);
    }

    private boolean unicodeAtEnd() {
        return this.walked(new ArrayList<>());
    }

    private boolean walked(List<Integer> found) {
        Deque<Boolean> scopes = new ArrayDeque<>(List.of(this.unicodeAtStart()));
        int index = 0;
        while (index < this.expression().length()) {
            index = this.past(index, scopes, found);
        }
        return scopes.getLast();
    }

    private int past(int index, Deque<Boolean> scopes, List<Integer> found) {
        boolean unicode = scopes.getFirst();
        return switch (this.expression().charAt(index)) {
            case ESCAPE -> this.escaped(index, unicode, found);
            case CLASS_OPENING -> this.classEnd(index, unicode, found);
            case GROUP_OPENING -> this.opened(index, scopes);
            case GROUP_CLOSING -> closed(index, scopes);
            default -> index + 1;
        };
    }

    private int escaped(int index, boolean unicode, List<Integer> found) {
        int end = Math.min(index + ESCAPED, this.expression().length());
        String construct = this.expression().substring(index + 1, end);
        if (!unicode && WORD_CONSTRUCTS.contains(construct)) {
            found.add(index);
        }
        return QUOTE.equals(construct) ? this.quoteEnd(end) : end;
    }

    private int quoteEnd(int from) {
        int end = this.expression().indexOf(QUOTE_END, from);
        return end < 0 ? this.expression().length() : end + QUOTE_END.length();
    }

    /*
     * A closing bracket written first in a class, or first after its negation, is a literal member.
     */
    private int classEnd(int index, boolean unicode, List<Integer> found) {
        int position = this.skipped(this.skipped(index + 1, NEGATION), CLASS_CLOSING);
        int depth = 1;
        while (position < this.expression().length() && depth > 0) {
            char read = this.expression().charAt(position);
            depth += nesting(read);
            position = read == ESCAPE ? this.escaped(position, unicode, found) : position + 1;
        }
        return position;
    }

    private static int nesting(char read) {
        if (read == CLASS_OPENING) {
            return 1;
        }
        return read == CLASS_CLOSING ? -1 : 0;
    }

    private int skipped(int position, char optional) {
        boolean present = position < this.expression().length() && this.expression().charAt(position) == optional;
        return present ? position + 1 : position;
    }

    private int opened(int index, Deque<Boolean> scopes) {
        Matcher flags = FLAGS.matcher(this.expression()).region(index, this.expression().length());
        if (!flags.lookingAt()) {
            scopes.addFirst(scopes.getFirst());
            return index + 1;
        }
        boolean unicode = applied(flags, scopes.getFirst());
        if (!SCOPED.equals(flags.group(FLAGS_END))) {
            scopes.removeFirst();
        }
        scopes.addFirst(unicode);
        return flags.end();
    }

    private static int closed(int index, Deque<Boolean> scopes) {
        if (scopes.size() > 1) {
            scopes.removeFirst();
        }
        return index + 1;
    }

    private static boolean applied(Matcher flags, boolean unicode) {
        boolean enabled = flags.group("enabled").contains(UNICODE_FLAG);
        boolean kept = unicode && !flags.group("disabled").contains(UNICODE_FLAG);
        return enabled || kept;
    }
}
