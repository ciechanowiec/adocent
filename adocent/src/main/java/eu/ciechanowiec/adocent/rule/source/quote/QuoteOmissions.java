package eu.ciechanowiec.adocent.rule.source.quote;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The omissions a quote marks, and the passages of source wording it keeps between them.
 *
 * <p>A quote may leave out source wording between two passages it keeps. It marks the omission
 * with three periods in square brackets, typed {@code [...]} because the plus signs around a quote
 * keep its brackets from ending the footnote and would print a backslash. A mark the
 * author adds is written with three periods like every other ellipsis the author writes. Three
 * periods alone, the single-character ellipsis and either of them in round or square brackets mark
 * the same omission in other styles. Each of them can also be wording of the source itself, as the
 * marker a published ruling puts in place of a name, so a quote that writes one is read as an
 * omission only when the source does not carry the quote as written.
 *
 * @param quote the quote as the footnote writes it
 */
public record QuoteOmissions(CharSequence quote) {

    private static final String SPACE = " ";

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final Pattern ESCAPED_BRACKET = Pattern.compile("\\\\]");

    private static final String MARKER = "[...]";

    private static final String ELLIPSIS = "(?:\\.\\.\\.|\\x{2026})";

    private static final Pattern MARKED = Pattern.compile("\\s*" + Pattern.quote(MARKER) + "\\s*");

    private static final Pattern MARKS = Pattern.compile(
        "\\s*(?:\\[" + ELLIPSIS + "]|\\(" + ELLIPSIS + "\\)|" + ELLIPSIS + ")\\s*"
    );

    /**
     * Gives a quote in the form it is searched for: escaped closing brackets restored and whitespace
     * runs collapsed.
     *
     * @param quote the quote as the footnote writes it
     * @return the searchable quote
     */
    static String searchable(CharSequence quote) {
        return RUN.matcher(ESCAPED_BRACKET.matcher(quote).replaceAll("]")).replaceAll(SPACE).strip();
    }

    /**
     * Gives the passages the quote keeps between the omissions it marks with {@code [...]}.
     *
     * @return the passages in quote order, or nothing when the quote marks no omission that way
     */
    List<String> marked() {
        return passages(MARKED);
    }

    /**
     * Gives the passages the quote keeps when every mark of an omission is read as one.
     *
     * @return the passages in quote order, or nothing when the quote writes no such mark
     */
    List<String> variants() {
        return passages(MARKS);
    }

    /**
     * Gives the first mark of an omission the quote writes in a form other than {@code [...]}.
     *
     * @return the mark as written, or nothing when every mark is {@code [...]}
     */
    public Optional<String> variant() {
        return MARKS.matcher(searchable(this.quote())).results().map(MatchResult::group).map(String::strip)
            .filter(mark -> !MARKER.equals(mark)).findFirst();
    }

    private List<String> passages(Pattern marks) {
        String searched = searchable(this.quote());
        return marks.matcher(searched).find()
            ? Arrays.stream(marks.split(searched)).filter(passage -> !passage.isBlank()).toList() : List.of();
    }
}
