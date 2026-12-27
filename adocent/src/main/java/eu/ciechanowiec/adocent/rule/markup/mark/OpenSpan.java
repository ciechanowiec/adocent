package eu.ciechanowiec.adocent.rule.markup.mark;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * An inline span whose closing mark stands directly before a letter or digit and so doesn't close it.
 *
 * <p>Asciidoctor closes a span held by one underscore, asterisk, hash or backtick only where a word ends.
 * Text glued to the closing mark leaves the span open: both marks appear as characters, or the span runs on
 * to the next mark of its kind and formats the words between. A doubled mark closes wherever it stands.
 *
 * <p>The mark that opens the span has to stand where Asciidoctor accepts one, so an underscore inside an
 * identifier and a hash after a word open nothing. The marks are paired from left to right within one
 * paragraph, list item or table cell, so the closing mark of one span never opens another. Links,
 * cross-references, character references and code are read by the shared author view, which hides them.
 *
 * @param line the line the closing mark stands on
 * @param mark the mark that holds the span
 * @param end  the offset in that line just past the closing mark
 */
public record OpenSpan(SourceLine line, String mark, int end) {

    /*
     * What Asciidoctor takes for part of a word. A raised digit or a fraction is a number to Unicode and yet
     * ends a word there, so a mark before one closes.
     */
    private static final String WORD = "\\p{L}\\p{M}\\p{Nd}\\p{Nl}\\p{Pc}";

    /*
     * A span that closes at a later mark, with every mark of its kind before that one inside a word, as in
     * _user_id_, holds those marks as characters the author meant. The repetition is possessive, because Java
     * would otherwise descend once for each character of a long line and exhaust its stack.
     */
    private static final String CLOSED
        = "%2$s(?!%2$s)\\S(?:(?!%2$s).|(?<=[%1$s])%2$s(?=[%1$s]))*+(?<![\\s\\\\])%2$s(?![%1$s]|%2$s)";

    /*
     * A mark right after an opening bracket opens the text of a link or a macro and closes nothing. Both
     * marks stand on one line, because a lone mark would otherwise pair with one inside a word of a later line.
     */
    private static final String OPEN
        = "(%2$s)(?!%2$s)\\S(?:(?:(?!%2$s)[^\\n\\x0B])*(?!%2$s)[^\\s\\\\\\[])?%2$s(?=[%1$s])(?!%2$s)";

    /*
     * A span that closes is matched as well, though without the group that names the mark, so that the
     * search goes on after its closing mark, as it does in Asciidoctor.
     */
    private static final String SPAN = "(?:" + CLOSED + "|" + OPEN + ")";

    private static final List<Pattern> FORMATTED = patterns("(?<![%1$s;:}\\\\]|%2$s)" + SPAN, "_", "[*]", "#");

    private static final List<Pattern> LANGUAGE = patterns(
        "(?<![%1$s;:}\\\\])\\[\\.lang-[a-z]{2,3}(?:-[A-Za-z0-9]{1,8})*+]" + SPAN, "_", "[*]", "#"
    );

    private static final List<Pattern> CODED = patterns("(?<![%1$s;:\"'}\\\\]|%2$s)" + SPAN, "`");

    private static final Pattern MARKS = Pattern.compile("[_*#`]");

    private static final char HIDDEN = '-';

    /**
     * Finds every such span of a document.
     *
     * @param parsed the document to read
     * @return the spans, in no particular order
     */
    public static List<OpenSpan> in(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        List<MarkupLine> lines = new MarkupReading(parsed).lines();
        MarkScopes scopes = new MarkScopes(parsed);
        return Stream.of(
            matched(scopes, FORMATTED, number -> formatted(lines.get(number - 1), masked.at(number).text())),
            matched(scopes, LANGUAGE, number -> live(lines.get(number - 1), MarkupLine::markupMasked)),
            matched(
                scopes, CODED, number -> live(
                    lines.get(number - 1), line -> visible(line.text(), line.quotationMasked())
                )
            )
        ).flatMap(spans -> spans).toList();
    }

    private static String formatted(MarkupLine line, String shown) {
        return visible(visible(line.text(), shown), AnchorDeclarations.withoutPassthrough(line.text()));
    }

    private static String live(MarkupLine line, Function<MarkupLine, String> view) {
        return line.prose() ? view.apply(line) : " ".repeat(line.text().length());
    }

    /*
     * The text with each mark a view of it hides replaced by a hyphen. What else the view hides stays,
     * because the character beside a mark decides whether the mark opens or closes.
     */
    private static String visible(String written, CharSequence view) {
        StringBuilder visible = new StringBuilder(written);
        MARKS.matcher(written).results().mapToInt(MatchResult::start)
            .filter(at -> view.charAt(at) != written.charAt(at))
            .forEach(at -> visible.setCharAt(at, HIDDEN));
        return visible.toString();
    }

    private static List<Pattern> patterns(String expression, String... marks) {
        return Stream.of(marks).map(mark -> Pattern.compile(expression.formatted(WORD, mark))).toList();
    }

    private static Stream<OpenSpan> matched(MarkScopes scopes, List<Pattern> patterns, IntFunction<String> view) {
        String text = scopes.text(view);
        return patterns.stream().flatMap(pattern -> pattern.matcher(text).results())
            .filter(span -> span.start(1) >= 0)
            .map(span -> scopes.ending(span.group(1), span.end()));
    }

    /**
     * Gives the rest of the line after the closing mark.
     *
     * @return the text glued to the mark
     */
    public String tail() {
        return this.line().text().substring(this.end());
    }

    /**
     * Gives the place of the character glued to the closing mark.
     *
     * @return the span of that character
     */
    public SourceSpan following() {
        return new SourceSpan(
            this.line().path(), this.line().number(), this.end() + 1, this.line().number(), this.end() + 1
        );
    }
}
