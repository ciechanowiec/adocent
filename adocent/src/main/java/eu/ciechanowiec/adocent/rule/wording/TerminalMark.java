package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
     * Names the mark for a message, in the form a message says a wording ends with it.
     *
     * @param language the language of the message
     * @return the mark's name, with its article in English and in the instrumental case in Polish
     */
    public String name(Language language) {
        return WordingCatalog.carried().text(this.kind().named(), language);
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
        TYPED_ELLIPSIS("...", CommonMessage.ELLIPSIS_MARK),
        /**
         * The ellipsis character.
         */
        ELLIPSIS(Character.toString(0x2026), CommonMessage.ELLIPSIS_MARK),
        /**
         * A period.
         */
        PERIOD(".", CommonMessage.PERIOD_MARK),
        /**
         * A colon.
         */
        COLON(":", CommonMessage.COLON_MARK),
        /**
         * A semicolon.
         */
        SEMICOLON(";", CommonMessage.SEMICOLON_MARK),
        /**
         * A comma.
         */
        COMMA(",", CommonMessage.COMMA_MARK),
        /**
         * A question mark.
         */
        QUESTION("?", CommonMessage.QUESTION_MARK),
        /**
         * An exclamation mark.
         */
        EXCLAMATION("!", CommonMessage.EXCLAMATION_MARK);

        private final String written;

        private final CommonMessage named;

        Kind(String written, CommonMessage named) {
            this.written = written;
            this.named = named;
        }

        String written() {
            return this.written;
        }

        CommonMessage named() {
            return this.named;
        }
    }
}
