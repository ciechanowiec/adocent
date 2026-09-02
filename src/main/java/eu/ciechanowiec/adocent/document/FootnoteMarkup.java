package eu.ciechanowiec.adocent.document;

import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * A footnote macro as a same-length blank view of the source that writes it.
 *
 * <p>The source offsets of prose stay useful only when masking removes no character. Replacing each
 * complete footnote macro with spaces hides both its syntax and its internal punctuation while
 * retaining the offsets that put the surrounding wording back on the source line.
 */
@UtilityClass
final class FootnoteMarkup {

    private static final Pattern FOOTNOTE = Pattern.compile(
        "footnote:[\\p{Alnum}_.-]*\\[(?:\\\\.|[^]\\\\])*]"
    );

    /**
     * Gives the pattern that recognizes one complete footnote macro.
     *
     * @return the shared footnote-macro pattern
     */
    static Pattern pattern() {
        return FOOTNOTE;
    }

    /**
     * Blanks every complete footnote macro without changing the text length.
     *
     * @param written the source text to mask
     * @return the same-length text with each footnote macro replaced by spaces
     */
    static String blanked(CharSequence written) {
        String source = written.toString();
        StringBuilder masked = new StringBuilder(source);
        FOOTNOTE.matcher(source)
            .results()
            .forEach(
                match -> masked.replace(
                    match.start(), match.end(), " ".repeat(match.end() - match.start())
                )
            );
        return masked.toString();
    }

    /**
     * Moves a tokenizer boundary through the footnote macro it touches and adjacent footnotes.
     *
     * @param written  the unmodified source text
     * @param boundary the exclusive tokenizer boundary in the same-length blank view
     * @return the exclusive boundary after every attached footnote reached from that position
     */
    static int attachedEnd(CharSequence written, int boundary) {
        int adjusted = boundary;
        for (MatchResult match : FOOTNOTE.matcher(written).results().toList()) {
            if (match.start() <= adjusted && match.end() >= adjusted) {
                adjusted = match.end();
            }
        }
        return adjusted;
    }
}
