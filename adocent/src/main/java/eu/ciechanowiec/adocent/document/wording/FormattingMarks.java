package eu.ciechanowiec.adocent.document.wording;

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
 * <p>Five kinds of mark are given. A double underscore opens and closes italics wherever it stands,
 * even inside a word. A single underscore does so only at a word boundary, as {@link TermText} reads
 * it. A role span such as {@code [.underline]#words#} shows its words and none of its markup. A
 * caret or a tilde pair glued to a letter or digit raises or lowers the characters between them, as
 * in a written logo. The backtick of an AsciiDoc quotation mark or apostrophe curls the quote
 * character beside it, as {@link QuotationWording} reads it. An escaped mark is a character a reader
 * is shown, and is not given.
 *
 * <p>Bold and highlight marks are not given, because a bold label opening a paragraph is read as a
 * label apart from the sentence after it, and a grammar checker shown its words without the marks
 * would read the label and the sentence as one. The checks of single words and phrases read a word
 * the same however it is emphasized, so {@link #unemphasized(String)} takes out the marks of bold
 * and highlight as well.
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

    private static final Pattern CONSTRAINED_HIGHLIGHT = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N};:}\\\\\\]#])(#)[^#\\s](?:[^#\\n]*[^#\\s\\\\])?(#)(?![\\p{L}\\p{M}\\p{N}#])"
    );

    private static final Pattern UNCONSTRAINED_HIGHLIGHT = Pattern.compile(
        "(?<![\\\\\\]#])(##)(?=[^#\\s]).+?(?<=[^#\\s])(##)"
    );

    private static final Pattern CONSTRAINED_BOLD = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N};:}\\\\*])(\\*)[^*\\s](?:[^*\\n]*[^*\\s\\\\])?(\\*)(?![\\p{L}\\p{M}\\p{N}*])"
    );

    private static final Pattern UNCONSTRAINED_BOLD = Pattern.compile(
        "(?<![\\\\*])(\\*\\*)(?=[^*\\s]).+?(?<=[^*\\s])(\\*\\*)"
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
        IntStream quotations = QuotationWording.backticks(text);
        return new FormattingMarks(
            Stream.of(doubledMarks, singleMarks, roles, quotations).flatMapToInt(marks -> marks)
                .distinct().sorted().boxed().toList()
        );
    }

    /**
     * Gives a stretch of prose with every mark of emphasis read as a space.
     *
     * <p>The marks of italics, bold, highlight and roles are blanked, so a word is read the same
     * whether it is written plain or emphasized, and every character keeps its column. An escaped,
     * unmatched or inner mark stays, because it is a character the reader is shown.
     *
     * @param text the prose, which is one line of the sources
     * @return the prose of the same length, with each mark of emphasis read as a space
     */
    public static String unemphasized(String text) {
        StringBuilder plain = new StringBuilder(text);
        IntStream.concat(
            TermText.delimiters(text),
            IntStream.concat(
                Stream.of(CONSTRAINED_ROLE, UNCONSTRAINED_ROLE).flatMap(pattern -> pattern.matcher(text).results())
                    .flatMapToInt(FormattingMarks::groups),
                IntStream.concat(
                    paired(text, UNCONSTRAINED_HIGHLIGHT, CONSTRAINED_HIGHLIGHT),
                    paired(text, UNCONSTRAINED_BOLD, CONSTRAINED_BOLD)
                )
            )
        ).forEach(at -> plain.setCharAt(at, BLANK));
        return plain.toString();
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

    /*
     * A doubled mark opens and closes its span wherever it stands, and a single one only at a word
     * boundary. The doubled pairs are read first and blanked, so a single mark is never read as one
     * half of a doubled pair.
     */
    private static IntStream paired(String text, Pattern doubled, Pattern single) {
        List<MatchResult> unconstrained = doubled.matcher(text).results().toList();
        StringBuilder rest = new StringBuilder(text);
        unconstrained.stream().flatMapToInt(FormattingMarks::groups).forEach(at -> rest.setCharAt(at, BLANK));
        return IntStream.concat(
            unconstrained.stream().flatMapToInt(FormattingMarks::groups),
            single.matcher(rest).results().flatMapToInt(FormattingMarks::groups)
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
