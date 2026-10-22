package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The marks of one stretch of prose that render as formatting rather than as characters.
 *
 * <p>A reader is shown the slant of italic words, the line under an underlined phrase and the raised
 * letters of a superscript, and never the underscores, hashes, carets and tildes they are written
 * with. A grammar checker handed those marks reads a word with a mark glued to it as a word it does
 * not know, and a closing bracket of a role as punctuation lacking a space. Only the marks are given
 * here, so the words between them stay where the author wrote them.
 *
 * <p>The marks are read over a whole paragraph rather than over one sentence, because a pair of
 * marks may open in one sentence and close in another, and italics opened at the start of a
 * paragraph and closed at its end leave each sentence holding one mark of the pair alone.
 *
 * <p>Four kinds of mark are given. A double underscore opens and closes italics wherever it stands,
 * even inside a word. A single underscore does so only at a word boundary, as {@link TermText} reads
 * it. A role span such as {@code [.underline]#words#} shows its words and none of its markup. A
 * caret or a tilde pair glued to a letter or digit raises or lowers the characters between them, as
 * in a written logo. An escaped mark is a character a reader is shown, and is not given.
 *
 * @param positions the zero-based offsets of every formatting mark, in ascending order
 */
public record FormattingMarks(List<Integer> positions) {

    private static final Pattern UNCONSTRAINED_ITALIC = Pattern.compile("(?<!\\\\)__(?=[^_])(.+?)__");

    private static final Pattern CONSTRAINED_ROLE = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N};:}\\\\])(\\[[^]\\[\\s]+]#)[^#\\s](?:[^#]*[^#\\s])?(#)(?![\\p{L}\\p{M}\\p{N}#])"
    );

    private static final Pattern UNCONSTRAINED_ROLE = Pattern.compile(
        "(?<![\\\\\\[])(\\[[^]\\[\\s]+]##)(?=\\S).+?(##)"
    );

    private static final Pattern RAISED = Pattern.compile(
        "(?<=[\\p{L}\\p{N}])(\\^)[^\\s^]+?(\\^)|(?<=[\\p{L}\\p{N}])(~)[^\\s~]+?(~)"
    );

    private static final char BLANK = ' ';

    /**
     * Copies the offsets so that the reading stays the reading it was made as.
     */
    public FormattingMarks {
        positions = List.copyOf(positions);
    }

    /**
     * Reads the formatting marks of one stretch of prose.
     *
     * @param text the prose, which is one paragraph or one sentence of the sources
     * @return the marks of that prose
     */
    public static FormattingMarks of(String text) {
        List<MatchResult> doubled = UNCONSTRAINED_ITALIC.matcher(text).results().toList();
        StringBuilder single = new StringBuilder(text);
        doubled.forEach(found -> blank(single, found));
        IntStream doubledMarks = doubled.stream().flatMapToInt(FormattingMarks::outer);
        IntStream singleMarks = TermText.delimiters(single.toString());
        IntStream roles = Stream.of(CONSTRAINED_ROLE, UNCONSTRAINED_ROLE, RAISED)
            .flatMap(pattern -> pattern.matcher(text).results())
            .flatMapToInt(FormattingMarks::groups);
        return new FormattingMarks(
            IntStream.concat(doubledMarks, IntStream.concat(singleMarks, roles)).distinct().sorted().boxed().toList()
        );
    }

    /**
     * Finds every pair of marks that raises or lowers the characters between them inside a word.
     *
     * @param text the prose to read
     * @return the pairs, in the order they are written
     */
    public static Stream<MatchResult> raised(String text) {
        return RAISED.matcher(text).results();
    }

    /**
     * Reads a text in which nothing renders as formatting.
     *
     * @return the reading holding no marks
     */
    public static FormattingMarks none() {
        return new FormattingMarks(List.of());
    }

    @Override
    public List<Integer> positions() {
        return List.copyOf(this.positions);
    }

    /**
     * Gives the marks of one stretch of the prose, measured from where that stretch opens.
     *
     * @param from   the offset the stretch opens at
     * @param length the length of the stretch
     * @return the marks falling inside the stretch
     */
    public FormattingMarks within(int from, int length) {
        return new FormattingMarks(
            this.positions().stream().filter(at -> at >= from && at < from + length).map(at -> at - from).toList()
        );
    }

    private static void blank(StringBuilder text, MatchResult found) {
        outer(found).forEach(at -> text.setCharAt(at, BLANK));
    }

    private static IntStream outer(MatchResult found) {
        return IntStream.concat(
            IntStream.range(found.start(), found.start(1)), IntStream.range(found.end(1), found.end())
        );
    }

    private static IntStream groups(MatchResult found) {
        return IntStream.rangeClosed(1, found.groupCount())
            .filter(group -> found.start(group) >= 0)
            .flatMap(group -> IntStream.range(found.start(group), found.end(group)));
    }
}
