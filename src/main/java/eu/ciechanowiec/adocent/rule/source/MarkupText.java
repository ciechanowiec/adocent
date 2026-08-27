package eu.ciechanowiec.adocent.rule.source;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One page of markup, read for the text the page shows.
 *
 * <p>An archived web source is the page as it stood, scripts and styling included, and neither of
 * those is anything a reader saw, so both are dropped whole rather than stripped of their tags. What
 * is left is the text between the tags, with the references that stand for a character resolved,
 * because an author quoting a page quotes what the page displayed and not how it was encoded.
 *
 * @param written the page, as text
 */
record MarkupText(String written) {

    private static final Pattern HIDDEN = Pattern.compile(
        "<(script|style)\\b[^>]*>.*?</\\1\\s*>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    private static final Pattern TAG = Pattern.compile("<[^>]*>", Pattern.DOTALL);

    private static final Pattern REFERENCE = Pattern.compile("&(#[0-9]+|#[xX][0-9a-fA-F]+|[a-zA-Z]+);");

    private static final Map<String, String> NAMED = Map.of(
        "amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'", "nbsp", " "
    );

    private static final String SPACE = " ";

    private static final String NUMERIC = "#";

    private static final int DECIMAL = 10;

    private static final int HEXADECIMAL = 16;

    private static final char HEX_MARK = 'x';

    private static final int AFTER_MARK = 1;

    private static final int AFTER_BASE = 2;

    /**
     * Reads the text the page shows.
     *
     * @return the visible text, with the markup and the hidden elements gone
     */
    String visible() {
        String bare = TAG.matcher(
            COMMENT.matcher(HIDDEN.matcher(this.written()).replaceAll(SPACE)).replaceAll(SPACE)
        ).replaceAll(SPACE);
        return REFERENCE.matcher(bare).replaceAll(MarkupText::resolved);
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
