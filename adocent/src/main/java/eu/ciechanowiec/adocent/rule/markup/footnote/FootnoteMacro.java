package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.document.inline.MacroBody;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import java.util.List;
import java.util.regex.Pattern;

/**
 * One footnote macro as the document writes it.
 *
 * <p>The parsed model holds a footnote as its identifier and its text, which is what the citation
 * rules need and not what the footnote markup rules need. They judge where the macro was written and
 * what stands between its brackets before Asciidoctor decided where those brackets end, so they read
 * the macro off the line instead.
 *
 * @param line  the line the macro is written on
 * @param start the offset into the line the macro starts at
 * @param end   the offset into the line just past the bracket opening the macro body
 */
public record FootnoteMacro(MarkupLine line, int start, int end) {

    private static final Pattern OPEN = Pattern.compile("(?U)footnote:([\\w-]*)\\[");

    /**
     * Gives every footnote macro written on a line, as the line writes it.
     *
     * @param line the line to read
     * @return the macros, in the order they are written
     */
    static List<FootnoteMacro> in(MarkupLine line) {
        return found(line, line.text());
    }

    /**
     * Gives every footnote macro written on a line outside its monospaced spans.
     *
     * @param line the line to read
     * @return the macros, in the order they are written
     */
    static List<FootnoteMacro> outsideCode(MarkupLine line) {
        return found(line, line.codeMasked());
    }

    /**
     * Says whether a stretch of text opens with a footnote macro.
     *
     * @param text the text to read
     * @return whether a footnote macro starts at its first character
     */
    public static boolean opens(CharSequence text) {
        return OPEN.matcher(text).lookingAt();
    }

    /**
     * Says whether a stretch of text holds a footnote macro anywhere.
     *
     * @param text the text to read
     * @return whether the text writes a footnote macro
     */
    public static boolean holds(CharSequence text) {
        return OPEN.matcher(text).find();
    }

    /**
     * Gives the one-based column the macro starts at.
     *
     * @return that column
     */
    int column() {
        return this.start() + 1;
    }

    /**
     * Gives the body of the macro, to be read the way Asciidoctor reads it.
     *
     * @return the body, starting just past the bracket that opens it
     */
    MacroBody body() {
        return new MacroBody(this.line().text(), this.end());
    }

    private static List<FootnoteMacro> found(MarkupLine line, CharSequence text) {
        return OPEN.matcher(text)
            .results()
            .map(match -> new FootnoteMacro(line, match.start(), match.end()))
            .toList();
    }
}
