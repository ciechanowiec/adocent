package eu.ciechanowiec.adocent.document.wording;

import java.util.Map;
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
 * composed letter. A reference to one of the attributes Asciidoctor defines for a character, such as
 * {@code {plus}} or {@code {nbsp}}, shows that character, and the notation Asciidoctor replaces
 * with a symbol, such as {@code (TM)} or {@code ...}, shows the symbol. Each is read here for the reading of
 * {@link ReferenceNaming} a grammar checker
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

    /*
     * The attributes Asciidoctor defines for a character, and the replacements it makes of a
     * copyright, registered or trademark sign and of an ellipsis. A backslash before either keeps it
     * as written.
     */
    private static final Pattern NOTATED = Pattern.compile(
        "(?<!\\\\)(?:\\{([a-z]+(?:-[a-z]+)?)}|\\((C|R|TM)\\)|(\\.\\.\\.))"
    );

    private static final Map<String, String> CHARACTERS = Map.ofEntries(
        Map.entry("blank", ""), Map.entry("empty", ""), Map.entry("sp", " "), Map.entry("nbsp", " "),
        Map.entry("zwsp", ""), Map.entry("wj", ""), Map.entry("apos", "'"), Map.entry("quot", "\""),
        Map.entry("lsquo", Character.toString(0x2018)), Map.entry("rsquo", Character.toString(0x2019)), Map.entry(
            "ldquo", Character.toString(0x201C)
        ),
        Map.entry("rdquo", Character.toString(0x201D)), Map.entry("deg", Character.toString(0x00B0)), Map.entry(
            "plus", "+"
        ),
        Map.entry("brvbar", Character.toString(0x00A6)), Map.entry("vbar", "|"), Map.entry("amp", "&"), Map.entry(
            "lt", "<"
        ),
        Map.entry("gt", ">"), Map.entry("startsb", "["), Map.entry("endsb", "]"), Map.entry("caret", "^"),
        Map.entry("asterisk", "*"), Map.entry("tilde", "~"), Map.entry("backslash", "\\"),
        Map.entry("backtick", "`"), Map.entry("two-colons", "::"), Map.entry("two-semicolons", ";;"),
        Map.entry("cpp", "C++"), Map.entry("pp", "++")
    );

    private static final Map<String, String> SIGNS = Map.of(
        "C", Character.toString(0x00A9), "R", Character.toString(0x00AE), "TM", Character.toString(0x2122)
    );

    private static final String ELLIPSIS = Character.toString(0x2026);

    private static final int ATTRIBUTE = 1;

    private static final int SIGN = 2;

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
     * Finds every attribute reference and replacement that may show a character of its own.
     *
     * @param text the text to read
     * @return the notation, in the order it is written
     */
    static Stream<MatchResult> notated(String text) {
        return NOTATED.matcher(text).results();
    }

    /**
     * Gives the characters one attribute reference or replacement shows.
     *
     * @param notation notation {@link #notated(String)} found
     * @return the characters, which are none for an attribute that renders nothing, or nothing at all
     *         when the reference names an attribute Asciidoctor does not define for a character
     */
    static Optional<String> shown(MatchResult notation) {
        if (notation.start(ATTRIBUTE) >= 0) {
            return Optional.ofNullable(CHARACTERS.get(notation.group(ATTRIBUTE)));
        }
        return Optional.of(notation.start(SIGN) >= 0 ? SIGNS.getOrDefault(notation.group(SIGN), ELLIPSIS) : ELLIPSIS);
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
