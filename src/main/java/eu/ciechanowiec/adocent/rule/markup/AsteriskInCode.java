package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Rejects an odd number of bolding asterisks inside a monospaced span.
 *
 * <p>Asciidoctor applies bold inside a monospaced span, so an asterisk written there as a character
 * of the content is read as a delimiter. One such asterisk finds its partner in the next asterisk of
 * the paragraph, which is usually somewhere else entirely, and the text between them is bolded while
 * both asterisks vanish. The conversion succeeds. Wrapping the span in plus signs renders it as it
 * is written, which is what the span was written for.
 */
record AsteriskInCode() implements BuiltInCheck {

    private static final Pattern PASSTHROUGH = Pattern.compile("\\+\\+.*?\\+\\+");

    private static final char ASTERISK = '*';

    private static final char ESCAPE = '\\';

    private static final int PAIR = 2;

    @Override
    public RuleId id() {
        return MarkupReading.rule("AsteriskInCode");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(CodeSpan::interpreted)
            .filter(span -> delimiting(span.inner()) % PAIR == 1)
            .map(AsteriskInCode::finding)
            .toList();
    }

    private static Finding finding(CodeSpan span) {
        return new Finding(
            span.line().at(span.column()),
            "Odd number of asterisks inside a monospaced span, where Asciidoctor reads the odd one "
                + "as a bold delimiter and pairs it with an asterisk elsewhere in the paragraph",
            Optional.empty()
        );
    }

    /*
     * An asterisk with a word character on each side of it is a character of a name rather than a
     * delimiter, and Asciidoctor treats it as one, so it is not counted.
     */
    private static long delimiting(String inner) {
        String read = MarkupLine.blanked(inner, PASSTHROUGH);
        return IntStream.range(0, read.length())
            .filter(index -> read.charAt(index) == ASTERISK)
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
