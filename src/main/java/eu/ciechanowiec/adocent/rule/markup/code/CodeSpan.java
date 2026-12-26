package eu.ciechanowiec.adocent.rule.markup.code;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * One monospaced span written on a line.
 *
 * <p>A monospaced span holds a technical literal rather than live markup, so markup shown inside one
 * is an example rather than a defect. Several rules nevertheless judge the span itself, because
 * Asciidoctor still runs its inline substitutions over the content: an anchor written there
 * registers, an asterisk there delimits, and a URL there autolinks past the closing delimiter. Both
 * readings need the same span, found the same way.
 *
 * @param line  the line the span is written on
 * @param start the offset into the line the span starts at
 * @param end   the offset just past the last character of the span
 */
public record CodeSpan(MarkupLine line, int start, int end) {

    private static final Pattern SPAN = Pattern.compile("`+[^`]*`+");

    private static final char DELIMITER = '`';

    private static final char PASSTHROUGH = '+';

    private static final int WRAPPED = 2;

    /**
     * Gives every monospaced span written on a line.
     *
     * <p>Protected literal text is masked before finding delimiters, so backticks printed inside
     * an example cannot close its enclosing span. The retained span still reads the original source.
     *
     * @param line the line to read
     * @return the spans, in the order they are written
     */
    public static List<CodeSpan> in(MarkupLine line) {
        return SPAN.matcher(AnchorDeclarations.withoutPassthrough(line.text()))
            .results()
            .map(match -> new CodeSpan(line, match.start(), match.end()))
            .toList();
    }

    /**
     * Gives the content of the span, without the delimiters holding it.
     *
     * @return the text between the backticks
     */
    public String inner() {
        String written = this.line().text().substring(this.start(), this.end());
        int opening = leading(written);
        int closing = written.length() - trailing(written);
        return closing > opening ? written.substring(opening, closing) : "";
    }

    /*
     * A span written as delimiters and nothing else opens and closes with the same characters, which
     * is why the two counts are allowed to meet and the content is then empty.
     */
    private static int leading(CharSequence written) {
        return Math.toIntExact(
            IntStream.range(0, written.length())
                .takeWhile(index -> written.charAt(index) == DELIMITER)
                .count()
        );
    }

    private static int trailing(CharSequence written) {
        return Math.toIntExact(
            IntStream.iterate(written.length() - 1, index -> index >= 0, index -> index - 1)
                .takeWhile(index -> written.charAt(index) == DELIMITER)
                .count()
        );
    }

    /**
     * Says whether the content of the span is read as markup rather than passed through literally.
     *
     * <p>The question is asked this way round because every rule that asks it objects to something
     * in the content of a span, and a span wrapped in plus signs renders its content as it stands.
     *
     * @return whether the content of the span is not wrapped in plus signs
     */
    public boolean interpreted() {
        String inner = this.inner();
        return inner.length() < WRAPPED
            || inner.charAt(0) != PASSTHROUGH
            || inner.charAt(inner.length() - 1) != PASSTHROUGH;
    }

    /**
     * Says whether the span is written with delimiters that close it against the text beside it.
     *
     * <p>A span held by one backtick is constrained: Asciidoctor closes it only where a word ends,
     * so a macro written tight against it leaves the span unclosed. A span held by two or more is
     * unconstrained and closes wherever its delimiter stands, whatever follows.
     *
     * @return whether more than one delimiter opens the span
     */
    public boolean unconstrained() {
        return leading(this.line().text().substring(this.start(), this.end())) >= WRAPPED;
    }

    /**
     * Gives the one-based column the span starts at.
     *
     * @return the column of the opening delimiter
     */
    public int column() {
        return this.start() + 1;
    }

    /**
     * Gives the one-based column of the first character after the span.
     *
     * @return the column the text following the span starts at
     */
    public int following() {
        return this.end() + 1;
    }

    /**
     * Gives the rest of the line after the span.
     *
     * @return the text following the closing delimiter
     */
    public String tail() {
        return this.line().text().substring(this.end());
    }
}
