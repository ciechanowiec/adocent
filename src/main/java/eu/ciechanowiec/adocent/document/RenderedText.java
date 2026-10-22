package eu.ciechanowiec.adocent.document;

import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The characters of a text that a reader is shown otherwise than as they are written.
 *
 * <p>A link written with empty brackets shows its address, a numeric character reference shows the
 * character it codes, and a letter written with its accent as a separate combining mark shows one
 * composed letter. Each is read here for the reading of {@link ReferenceNaming} a grammar checker
 * is given, which reads a text as a reader is shown it.
 */
@UtilityClass
final class RenderedText {

    /*
     * A link written with empty brackets shows its address, and a link macro shows it without the
     * prefix naming the macro.
     */
    private static final Pattern ADDRESSED = Pattern.compile(
        "(?<![A-Za-z0-9])(?:link:)?((?:https?|ftp):[^\\s\\[]*)\\[\\^?]"
    );

    private static final Pattern CODED = Pattern.compile("&#(?:([0-9]{1,7})|[xX]([0-9a-fA-F]{1,6}));");

    private static final int DECIMAL = 1;

    private static final int HEXADECIMAL = 2;

    private static final int HEXADECIMAL_RADIX = 16;

    /**
     * Finds every link that shows its own address.
     *
     * @param text the text to read
     * @return the links, each with the address it shows as its first group
     */
    static Stream<MatchResult> addressed(String text) {
        return ADDRESSED.matcher(text).results();
    }

    /**
     * Finds every numeric character reference.
     *
     * @param text the text to read
     * @return the references, in the order they are written
     */
    static Stream<MatchResult> coded(String text) {
        return CODED.matcher(text).results();
    }

    /**
     * Gives the character one numeric character reference codes.
     *
     * @param reference a reference {@link #coded(String)} found
     * @return the character, or nothing when the reference codes no character or a space, which a
     *         reference keeps from being folded into the spaces around it
     */
    static Optional<String> character(MatchResult reference) {
        int point = reference.start(DECIMAL) < 0
            ? Integer.parseInt(reference.group(HEXADECIMAL), HEXADECIMAL_RADIX)
            : Integer.parseInt(reference.group(DECIMAL));
        boolean printed = Character.isValidCodePoint(point) && !Character.isWhitespace(point)
            && !Character.isSpaceChar(point);
        return printed ? Optional.of(Character.toString(point)) : Optional.empty();
    }

    /**
     * Gives the end of the letter that opens at one offset, together with every combining mark
     * written after it.
     *
     * @param text   the text to read
     * @param hidden which characters of the text a reader is not shown
     * @param at     the offset the letter opens at
     * @return the offset one past the last combining mark of the letter
     */
    static int composed(String text, boolean[] hidden, int at) {
        int end = at + 1;
        while (end < text.length() && !hidden[end] && combining(text.charAt(end))) {
            end++;
        }
        return end;
    }

    private static boolean combining(char character) {
        int type = Character.getType(character);
        return type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
            || type == Character.ENCLOSING_MARK;
    }
}
