package eu.ciechanowiec.adocent.rule.wording;

import java.util.Arrays;
import java.util.Optional;

/**
 * The punctuation mark that closes a heading or a paragraph header.
 *
 * <p>An ellipsis is read as one mark, typed either as three periods or as the single character, so
 * its last period is never mistaken for a terminal period. Trailing whitespace is not part of the
 * wording. A heading closed by a quotation mark, a code span, a bracket, or any other character is
 * not closed by a punctuation mark.
 *
 * @param offset the first character of the mark within the wording
 * @param kind   the mark itself
 */
public record TerminalMark(int offset, Kind kind) {

    /**
     * Reads the mark that closes the wording.
     *
     * @param wording the heading or header wording
     * @return the closing mark, or empty when the wording ends otherwise
     */
    public static Optional<TerminalMark> of(String wording) {
        String trimmed = wording.stripTrailing();
        return Arrays.stream(Kind.values())
            .filter(kind -> trimmed.endsWith(kind.written()))
            .findFirst()
            .map(kind -> new TerminalMark(trimmed.length() - kind.written().length(), kind));
    }

    /**
     * Names the mark for a message.
     *
     * @return the mark's name with its article
     */
    public String name() {
        return this.kind().named();
    }

    /**
     * Counts the characters the mark occupies.
     *
     * @return the mark's length
     */
    public int length() {
        return this.kind().written().length();
    }

    /**
     * Gives the position after the mark.
     *
     * @return one past the mark's last character within the wording
     */
    public int end() {
        return this.offset() + this.length();
    }

    /**
     * A closing punctuation mark, listed so that the typed ellipsis is tried before the period.
     */
    public enum Kind {

        /**
         * Three periods typed in place of the ellipsis character.
         */
        TYPED_ELLIPSIS("...", "an ellipsis"),
        /**
         * The ellipsis character.
         */
        ELLIPSIS(Character.toString(0x2026), "an ellipsis"),
        /**
         * A period.
         */
        PERIOD(".", "a period"),
        /**
         * A colon.
         */
        COLON(":", "a colon"),
        /**
         * A semicolon.
         */
        SEMICOLON(";", "a semicolon"),
        /**
         * A comma.
         */
        COMMA(",", "a comma"),
        /**
         * A question mark.
         */
        QUESTION("?", "a question mark"),
        /**
         * An exclamation mark.
         */
        EXCLAMATION("!", "an exclamation mark");

        private final String written;

        private final String named;

        Kind(String written, String named) {
            this.written = written;
            this.named = named;
        }

        String written() {
            return this.written;
        }

        String named() {
            return this.named;
        }
    }
}
