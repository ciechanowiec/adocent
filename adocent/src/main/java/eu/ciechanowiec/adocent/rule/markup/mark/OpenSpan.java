package eu.ciechanowiec.adocent.rule.markup.mark;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.code.CodeSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * An inline span whose closing mark stands directly before a letter or digit and so doesn't close it.
 *
 * <p>Asciidoctor closes a span held by one underscore, asterisk, hash or backtick only where a word ends.
 * Text glued to the closing mark leaves the span open: both marks appear as characters, or the span runs on
 * to the next mark of its kind and formats the words between. A doubled mark closes wherever it stands.
 *
 * <p>The mark that opens the span has to stand where Asciidoctor accepts one, so an underscore inside an
 * identifier and a hash after a word open nothing. Links, cross-references, character references and code
 * are read by the shared author view, which hides them.
 *
 * @param line the line the span is written on
 * @param mark the mark that holds the span
 * @param end  the offset just past the closing mark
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

    private static final String OPEN = "(?!" + CLOSED
        + ")(%2$s)(?!%2$s)\\S(?:(?:(?!%2$s).)*(?!%2$s)[^\\s\\\\])?%2$s(?=[%1$s])(?!%2$s)";

    private static final List<Pattern> FORMATTED = patterns("(?<![%1$s;:}\\\\]|%2$s)" + OPEN);

    private static final List<Pattern> LANGUAGE = patterns(
        "(?<![%1$s;:}\\\\])\\[\\.lang-[a-z]{2,3}(?:-[A-Za-z0-9]{1,8})*+]" + OPEN
    );

    private static final Pattern CLOSED_CODE = Pattern.compile(CLOSED.formatted(WORD, "`"));

    private static final Pattern LETTER = Pattern.compile("[%s]".formatted(WORD));

    private static final Pattern GLUED = Pattern.compile("[%s;:\"'`}\\\\]".formatted(WORD));

    private static final Pattern MARKS = Pattern.compile("[_*#]");

    private static final String CODE = "`";

    private static final char HIDDEN = '-';

    /**
     * Finds every such span of a document.
     *
     * @param parsed the document to read
     * @return the spans, line by line
     */
    public static List<OpenSpan> in(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        Stream<OpenSpan> formatted = IntStream.rangeClosed(1, masked.count()).boxed().flatMap(
            number -> matched(parsed.document().source().at(number), FORMATTED, visible(parsed, masked, number))
        );
        Stream<OpenSpan> others = new MarkupReading(parsed).prose().stream().flatMap(
            prose -> Stream.concat(matched(prose.written(), LANGUAGE, prose.markupMasked()), coded(prose))
        );
        return Stream.concat(formatted, others).toList();
    }

    /*
     * The line as written, with each mark the author view or a passthrough hides replaced by a hyphen. What
     * else it hides stays, because the character beside a mark decides whether the mark opens or closes.
     */
    private static String visible(ParsedDocument parsed, DocumentSource masked, int number) {
        String written = parsed.document().source().at(number).text();
        String shown = masked.at(number).text();
        String read = AnchorDeclarations.withoutPassthrough(written);
        StringBuilder visible = new StringBuilder(written);
        MARKS.matcher(written).results().mapToInt(MatchResult::start)
            .filter(at -> shown.charAt(at) != written.charAt(at) || read.charAt(at) != written.charAt(at))
            .forEach(at -> visible.setCharAt(at, HIDDEN));
        return visible.toString();
    }

    private static List<Pattern> patterns(String expression) {
        return Stream.of("_", "[*]", "#").map(mark -> Pattern.compile(expression.formatted(WORD, mark))).toList();
    }

    private static Stream<OpenSpan> matched(SourceLine line, List<Pattern> patterns, String text) {
        return patterns.stream().flatMap(pattern -> pattern.matcher(text).results())
            .map(span -> new OpenSpan(line, span.group(1), span.end()));
    }

    private static Stream<OpenSpan> coded(MarkupLine line) {
        return CodeSpan.in(line).stream().filter(span -> !span.unconstrained()).filter(OpenSpan::opened)
            .filter(span -> !CLOSED_CODE.matcher(line.text().substring(span.start())).lookingAt())
            .map(span -> new OpenSpan(line.written(), CODE, span.end()))
            .filter(span -> LETTER.matcher(span.tail()).lookingAt());
    }

    private static boolean opened(CodeSpan span) {
        String before = span.line().text().substring(0, span.start());
        return before.isEmpty() || !GLUED.matcher(before.substring(before.length() - 1)).matches();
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
