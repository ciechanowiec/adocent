package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * One required document fragment matched against the lines of a document.
 *
 * <p>A required document fragment is exact source text, so it is matched line for line rather than
 * parsed. Trailing whitespace is the one difference a match forgives, because it changes nothing a
 * renderer or a reader sees. A copy of the fragment shown inside a listing, a literal block or a
 * block comment is an illustration of the fragment rather than an occurrence of it, so the lines of
 * such a block are never a place the fragment is found at.
 *
 * @param source the expanded sources of the document
 * @param lines  the lines the fragment is written as
 */
record FragmentBlock(DocumentSource source, List<String> lines) {

    private static final Pattern QUOTING = Pattern.compile("^([-./])\\1{3,}$");

    FragmentBlock {
        lines = List.copyOf(lines);
    }

    @Override
    public List<String> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives the lines of the document as the fragment is matched against them.
     *
     * @return the text of every line, with the whitespace at its end removed
     */
    List<String> written() {
        return this.source().lines().stream()
            .map(SourceLine::text)
            .map(String::stripTrailing)
            .toList();
    }

    /**
     * Gives the line the document ends on.
     *
     * @return the last line of the document
     */
    SourceLine last() {
        return this.source().at(this.source().count());
    }

    /**
     * Gives the position of the first line of the fragment the document differs on.
     *
     * @param start the zero-based position in the document the fragment is matched from
     * @return the zero-based position in the fragment of the first difference, or an empty result
     *         when the document writes the whole fragment from that position on
     */
    OptionalInt difference(int start) {
        return this.difference(this.written(), start);
    }

    private OptionalInt difference(List<String> written, int start) {
        List<String> fragment = this.lines();
        return IntStream.range(0, fragment.size())
            .filter(at -> !read(written, start + at).equals(Optional.of(fragment.get(at))))
            .findFirst();
    }

    /**
     * Gives every position in the document the whole fragment is written from.
     *
     * <p>The lines of the document are read once for every position rather than once per position,
     * because a position is tried at every line and the document has as many lines as it has.
     *
     * @return the zero-based positions of the first line of each occurrence, in document order
     */
    List<Integer> occurrences() {
        Set<Integer> quoted = this.quoted();
        List<String> written = this.written();
        return IntStream.range(0, written.size())
            .filter(at -> !quoted.contains(at))
            .filter(at -> this.difference(written, at).isEmpty())
            .boxed()
            .toList();
    }

    /**
     * Gives the lines of the document that show text instead of using it.
     *
     * @return the index of every line inside a listing, a literal block or a block comment,
     *         counted from zero, together with the index of the delimiters of such a block
     */
    Set<Integer> quoted() {
        List<String> written = this.written();
        Collection<Integer> inside = new LinkedHashSet<>();
        Deque<String> open = new ArrayDeque<>();
        for (int at = 0; at < written.size(); at += 1) {
            if (stepped(open, written.get(at).strip())) {
                inside.add(at);
            }
        }
        return Set.copyOf(inside);
    }

    /*
     * A delimiter is part of the block it opens or closes, so the line it stands on is quoted along
     * with everything between the two.
     */
    private static boolean stepped(Deque<String> open, String token) {
        boolean delimiter = QUOTING.matcher(token).matches();
        if (delimiter) {
            turned(open, token);
        }
        return delimiter || !open.isEmpty();
    }

    /*
     * The same text opens and closes a block, and only the innermost open block can be closed, so a
     * delimiter that matches the block below closes it and one that does not is text of that block.
     */
    private static void turned(Deque<String> open, String token) {
        if (token.equals(open.peek())) {
            open.pop();
        } else if (open.isEmpty()) {
            open.push(token);
        }
    }

    private static Optional<String> read(List<String> written, int at) {
        return at >= 0 && at < written.size() ? Optional.of(written.get(at)) : Optional.empty();
    }
}
