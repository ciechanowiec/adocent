package eu.ciechanowiec.adocent.rule.markup.code;

import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The monospaced spans holding an odd number of one inline formatting mark.
 *
 * <p>Asciidoctor applies inline formatting inside a monospaced span, so a formatting mark written
 * there as a character of the content is read as a delimiter. One such mark finds its partner in the
 * next same mark of the paragraph, which is usually somewhere else entirely, and the text between
 * them is formatted while both marks vanish. The conversion succeeds. Wrapping the span in plus signs
 * renders it as it is written, which is what the span was written for.
 *
 * @param mark the formatting mark counted, such as the asterisk of bold
 */
record FormattingMarkInCode(char mark) {

    private static final Pattern PASSTHROUGH = Pattern.compile("\\+\\+.*?\\+\\+");

    private static final char ESCAPE = '\\';

    private static final int PAIR = 2;

    /**
     * Gives every monospaced span of the prose that holds an odd number of the mark.
     *
     * @param parsed the document to read
     * @return the spans, in the order they are written
     */
    List<CodeSpan> odd(ParsedDocument parsed) {
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(CodeSpan::interpreted)
            .filter(span -> this.delimiting(span.inner()) % PAIR == 1)
            .toList();
    }

    /*
     * A mark with a word character on each side of it is a character of a name rather than a
     * delimiter, and Asciidoctor treats it as one, so it is not counted.
     */
    private long delimiting(String inner) {
        String read = MarkupLine.blanked(inner, PASSTHROUGH);
        return IntStream.range(0, read.length())
            .filter(index -> read.charAt(index) == this.mark())
            .filter(index -> index == 0 || read.charAt(index - 1) != ESCAPE)
            .filter(index -> !enclosed(read, index))
            .count();
    }

    private static boolean enclosed(CharSequence read, int index) {
        return index > 0
            && index < read.length() - 1
            && Character.isLetterOrDigit(read.charAt(index - 1))
            && Character.isLetterOrDigit(read.charAt(index + 1));
    }
}
