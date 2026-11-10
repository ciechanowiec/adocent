package eu.ciechanowiec.adocent.vocabulary;

import java.util.List;
import java.util.function.Supplier;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.intellij.lang.annotations.MagicConstant;

/**
 * Literal term occurrences with source-preserving italic boundaries.
 *
 * @param written  the wording with its original source delimiters
 * @param unmarked the same wording with valid italic delimiters blanked
 */
public record TermText(String written, String unmarked) {

    private static final String WORD = "[\\p{L}\\p{M}\\p{N}_]";

    private static final String JOIN = "[./-]";

    private static final int CONTENT = 2;

    private static final Pattern ITALIC = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_\\\\])(_{1,2})([^_\\s](?:[^_\\r\\n]*[^_\\\\\\s])?)\\1"
            + "(?![\\p{L}\\p{M}\\p{N}_])"
    );

    /**
     * Prepares one offset-preserving reading for every term checked at this location.
     *
     * @param written the original wording
     */
    public TermText(String written) {
        this(written, unmarked(written));
    }

    /**
     * Bounds a complete multiword name while preserving punctuation around its occurrence.
     *
     * @param term  the literal name
     * @param flags the matching case policy
     * @return the literal expression at word boundaries
     */
    public static Pattern bounded(String term, @MagicConstant(flagsFromClass = Pattern.class) int flags) {
        return Pattern.compile("(?<!%s)%s(?!%s)".formatted(WORD, Pattern.quote(term), WORD), flags);
    }

    /**
     * Bounds a literal term without accepting a component of a longer identifier or dotted version.
     *
     * @param term  the complete literal term
     * @param flags the matching case policy
     * @return the bounded literal expression
     */
    public static Pattern complete(String term, @MagicConstant(flagsFromClass = Pattern.class) int flags) {
        return Pattern.compile(
            "(?<!%s)(?<!%s%s)%s(?!%s|%s%s)".formatted(WORD, WORD, JOIN, Pattern.quote(term), WORD, JOIN, WORD),
            flags
        );
    }

    /**
     * Says whether no complete occurrence contains the supplied source span.
     *
     * <p>Only valid italic delimiters are blanked. A finding may include those delimiters, but all
     * of its wording must lie inside the literal term. The offsets remain zero based and end exclusive.
     *
     * @param terms the accepted complete terms
     * @param from  the first source character
     * @param until one past the last source character
     * @return whether the source span remains outside the accepted occurrences
     */
    public boolean outside(Pattern terms, int from, int until) {
        return this.outside(() -> terms.matcher(this.unmarked()).results(), from, until);
    }

    /**
     * Says whether none of the given occurrences contains the supplied source span.
     *
     * <p>The answer is the one {@link #outside(Pattern, int, int)} gives when the occurrences are the
     * ones its pattern finds in the unmarked wording. A caller asking about many spans of one wording
     * finds the occurrences once and hands them here, rather than reading the whole wording again for
     * every span.
     *
     * @param occurrences the complete term occurrences in the unmarked wording
     * @param from        the first source character
     * @param until       one past the last source character
     * @return whether the source span remains outside the occurrences
     */
    public boolean outside(List<MatchResult> occurrences, int from, int until) {
        return this.outside(occurrences::stream, from, until);
    }

    private boolean outside(Supplier<Stream<MatchResult>> occurrences, int from, int until) {
        int first = IntStream.range(from, until).filter(this::content)
            .findFirst().orElse(until);
        int last = IntStream.range(first, until).filter(this::content)
            .max().stream().map(at -> at + 1).findFirst().orElse(first);
        return first == last || occurrences.get()
            .noneMatch(found -> found.start() <= first && found.end() >= last);
    }

    /**
     * Gives the original content bounds of every valid italic span.
     *
     * @return the spans in source order, excluding their delimiters
     */
    public List<ItalicSpan> italics() {
        return ITALIC.matcher(this.written()).results()
            .map(found -> new ItalicSpan(found.start(CONTENT), found.end(CONTENT))).toList();
    }

    private boolean content(int at) {
        return this.written().charAt(at) != '_' || this.unmarked().charAt(at) != ' ';
    }

    /**
     * Gives the position of every character that opens or closes a valid italic span.
     *
     * <p>Only paired single or double underscores at word boundaries delimit italics. Escaped,
     * unmatched and in-word underscores are wording and are not given.
     *
     * @param written the original wording
     * @return the zero-based positions of the italic delimiters, in ascending order
     */
    public static IntStream delimiters(String written) {
        return ITALIC.matcher(written).results().flatMapToInt(TermText::delimiters);
    }

    private static IntStream delimiters(MatchResult italic) {
        return IntStream.concat(
            IntStream.range(italic.start(), italic.start(CONTENT)),
            IntStream.range(italic.end(CONTENT), italic.end())
        );
    }

    private static String unmarked(String written) {
        StringBuilder result = new StringBuilder(written);
        delimiters(written).forEach(at -> result.setCharAt(at, ' '));
        return result.toString();
    }

    /**
     * The zero-based, end-exclusive source bounds of italic content.
     *
     * @param start the first content character
     * @param end   one past the last content character
     */
    public record ItalicSpan(int start, int end) {

        /**
         * Says whether the complete supplied range belongs to this content.
         *
         * @param from  the first character of the range
         * @param until one past its last character
         * @return whether the range lies wholly inside this span
         */
        public boolean contains(int from, int until) {
            return this.start() <= from && until <= this.end();
        }
    }
}
