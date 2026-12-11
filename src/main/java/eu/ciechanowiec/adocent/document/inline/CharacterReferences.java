package eu.ciechanowiec.adocent.document.inline;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Numeric and named references resolved identically in native headings and archived markup.
 *
 * @param text the text containing references
 */
public record CharacterReferences(String text) {

    private static final Pattern REFERENCE = Pattern.compile("&(#[0-9]+|#[xX][0-9a-fA-F]+|[a-zA-Z]+);");

    private static final Map<String, String> NAMED = Map.of(
        "amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'", "nbsp", " "
    );

    private static final String NUMERIC = "#";

    private static final int DECIMAL = 10;

    private static final int HEXADECIMAL = 16;

    private static final char HEX_MARK = 'x';

    private static final int AFTER_MARK = 1;

    private static final int AFTER_BASE = 2;

    /**
     * Resolves numeric references and the six ordinary markup character names.
     *
     * @return text with known references resolved and unknown spellings retained
     */
    public String resolved() {
        return REFERENCE.matcher(this.text()).replaceAll(match -> Matcher.quoteReplacement(resolved(match)));
    }

    private static String resolved(MatchResult reference) {
        String read = reference.group(1);
        return read.startsWith(NUMERIC)
            ? numbered(read).orElseGet(reference::group)
            : NAMED.getOrDefault(read.toLowerCase(Locale.ROOT), reference.group());
    }

    private static Optional<String> numbered(String read) {
        boolean hexadecimal = read.length() > AFTER_MARK
            && Character.toLowerCase(read.charAt(AFTER_MARK)) == HEX_MARK;
        String digits = read.substring(hexadecimal ? AFTER_BASE : AFTER_MARK);
        return point(digits, hexadecimal ? HEXADECIMAL : DECIMAL).stream()
            .filter(Character::isValidCodePoint)
            .mapToObj(Character::toString)
            .findFirst();
    }

    /*
     * The number a reference is written as, which is nothing at all when the digits do not read as
     * one. A page may write anything between the mark and the semicolon, and what it wrote then
     * stands for no character and is left where it was.
     */
    private static OptionalInt point(String digits, int base) {
        try {
            return OptionalInt.of(Integer.parseInt(digits, base));
        } catch (NumberFormatException _) {
            return OptionalInt.empty();
        }
    }
}
