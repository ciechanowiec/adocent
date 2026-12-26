package eu.ciechanowiec.adocent.rule.source.search;

import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * Superscript notation retained as text and distinguished from ordinary characters during a search.
 *
 * <p>Archives keep readable caret notation. A comparison encodes each superscript character as a
 * separate supplementary private-use sequence, so even a quote consisting of one ordinary digit
 * cannot match that digit inside a superscript. Existing private-use characters are escaped first,
 * which keeps literal source text distinct from the comparison encoding.
 *
 * <p>A superscript may be divided by the end of one line and by no more. A caret is also an ordinary
 * character of program text, where two of them can stand hundreds of lines apart, and the text between
 * them is not raised.
 */
@UtilityClass
public final class SuperscriptText {

    private static final String RAISED = "⁰¹²³⁴⁵⁶⁷⁸⁹";

    private static final Pattern UNICODE = Pattern.compile("[⁰¹²³⁴⁵⁶⁷⁸⁹]+");

    private static final Pattern MARKED = Pattern.compile("\\^([^\\^\\v]+(?:\\R[^\\^\\v]+)?)\\^|[⁰¹²³⁴⁵⁶⁷⁸⁹]+");

    private static final int ENCODED = 0xF0000;

    private static final int ESCAPE = 0x100010;

    private static final int HEXADECIMAL = 0x100000;

    private static final int RADIX = 16;

    private static final int RAISED_CHARACTER = 0xF0010;

    /**
     * Writes Unicode superscript digits in the same notation as an authored superscript.
     *
     * @param text the text with any mixture of Unicode and caret superscripts
     * @return the text with Unicode superscript runs written between carets
     */
    public static String marked(String text) {
        return UNICODE.matcher(text).replaceAll(
            match -> "^" + match.group().chars().mapToObj(character -> Integer.toString(RAISED.indexOf(character)))
                .collect(Collectors.joining()) + "^"
        );
    }

    /**
     * Keeps the characters of a superscript distinct from the same characters on the baseline.
     *
     * @param text the readable text
     * @return the text in the form used only for quotation comparison
     */
    public static String comparable(String text) {
        StringBuilder escaped = new StringBuilder(text.length());
        text.codePoints().forEach(character -> ordinary(escaped, character));
        return MARKED.matcher(escaped).replaceAll(
            match -> encoded(Optional.ofNullable(match.group(1)).orElseGet(match::group))
        );
    }

    private static void ordinary(StringBuilder text, int character) {
        if (character < ENCODED) {
            text.appendCodePoint(character);
        } else {
            text.appendCodePoint(ESCAPE);
            HexFormat.of().toHexDigits(character).chars().forEach(
                digit -> text.appendCodePoint(HEXADECIMAL + Character.digit(digit, RADIX))
            );
        }
    }

    private static String encoded(String text) {
        StringBuilder encoded = new StringBuilder();
        text.codePoints().forEach(character -> raised(encoded, character));
        return encoded.toString();
    }

    private static void raised(StringBuilder text, int character) {
        if (Character.isWhitespace(character) || Character.isSpaceChar(character)) {
            text.appendCodePoint(character);
        } else {
            encodedCharacter(text, character);
        }
    }

    private static void encodedCharacter(StringBuilder text, int character) {
        int digit = RAISED.indexOf(character);
        int literal = digit >= 0 ? '0' + digit : character;
        text.appendCodePoint(RAISED_CHARACTER);
        HexFormat.of().toHexDigits(literal).chars().forEach(
            hexadecimal -> text.appendCodePoint(ENCODED + Character.digit(hexadecimal, RADIX))
        );
    }
}
