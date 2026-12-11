package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import java.util.Optional;

/**
 * One line of an HTTP/1.1 byte stream, where it starts, and the offset right after its terminator.
 *
 * <p>RFC 9112 section 2.2 lets a recipient recognize a bare line feed as a line terminator, so a
 * line ends at a line feed with or without a carriage return before it. A carriage return anywhere
 * else stays in the line, where no grammar of the head accepts it.
 *
 * @param start the offset of the first byte of the line
 * @param text  the line without its terminator
 * @param next  the offset of the byte after the terminator
 */
record HttpLine(int start, String text, int next) {

    private static final char FEED = '\n';

    private static final char RETURN = '\r';

    /**
     * Reads the line starting at an offset.
     *
     * @param wire the byte stream, one character per octet
     * @param at   the offset the line starts at
     * @return the line, empty when no terminator follows before the stream ends
     */
    static Optional<HttpLine> at(String wire, int at) {
        int feed = wire.indexOf(FEED, at);
        if (feed < 0) {
            return Optional.empty();
        }
        int end = feed > at && wire.charAt(feed - 1) == RETURN ? feed - 1 : feed;
        return Optional.of(new HttpLine(at, wire.substring(at, end), feed + 1));
    }

    /**
     * Reads a line that the grammar requires to be terminated.
     *
     * @param wire   the byte stream, one character per octet
     * @param at     the offset the line starts at
     * @param reason what to report when the stream ends before a terminator
     * @return the line, or the fault naming the missing terminator
     */
    static HttpStep<HttpLine> required(String wire, int at, MarkupSyntaxMessage reason) {
        return at(wire, at).map(HttpStep::done).orElseGet(() -> HttpStep.failed(at, reason));
    }

    /**
     * Tells whether the line holds anything, which an empty line ending a section does not.
     *
     * @return whether the line has text
     */
    boolean filled() {
        return !this.text().isEmpty();
    }
}
