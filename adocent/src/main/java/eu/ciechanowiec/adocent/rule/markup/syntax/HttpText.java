package eu.ciechanowiec.adocent.rule.markup.syntax;

import lombok.experimental.UtilityClass;

/**
 * The character classes of the HTTP/1.1 head, read by scanning rather than by backtracking patterns.
 */
@UtilityClass
final class HttpText {

    private static final String DELIMITERS = "!#$%&'*+-.^_`|~";

    private static final char SPACE = ' ';

    private static final char TAB = '\t';

    private static final char VISIBLE_FIRST = 0x21;

    private static final char VISIBLE_LAST = 0x7E;

    private static final char OBSOLETE_FIRST = 0x80;

    private static final char OBSOLETE_LAST = 0xFF;

    /**
     * Tells whether a text is one RFC 9110 token.
     *
     * @param text the text to read
     * @return whether the text is a nonempty run of token characters
     */
    static boolean token(String text) {
        return !text.isEmpty() && text.chars().allMatch(HttpText::tokenCharacter);
    }

    /**
     * Tells whether a text consists of field-value characters: visible ones, obsolete text and whitespace.
     *
     * @param text the text to read
     * @return whether every character is allowed in a field value
     */
    static boolean value(String text) {
        return text.chars().allMatch(HttpText::valueCharacter);
    }

    /**
     * Removes the optional whitespace of RFC 9110, spaces and tabs, from both ends of a text.
     *
     * @param text the text to trim
     * @return the text without surrounding spaces and tabs
     */
    static String trimmed(String text) {
        int start = leading(text);
        return text.substring(start, trailing(text, start));
    }

    /**
     * Tells whether a line starts with a space or a tab, which in a header section is line folding.
     *
     * @param text the line to read
     * @return whether the first character is a space or a tab
     */
    static boolean folded(String text) {
        return !text.isEmpty() && blank(text.charAt(0));
    }

    private static int leading(String text) {
        int start = 0;
        while (start < text.length() && blank(text.charAt(start))) {
            start++;
        }
        return start;
    }

    private static int trailing(String text, int start) {
        int end = text.length();
        while (end > start && blank(text.charAt(end - 1))) {
            end--;
        }
        return end;
    }

    /**
     * Tells whether one character may stand in a token.
     *
     * @param character the character to read
     * @return whether it is an ASCII letter, a digit or one of the token delimiters
     */
    static boolean tokenCharacter(int character) {
        boolean alphanumeric = character < OBSOLETE_FIRST && Character.isLetterOrDigit(character);
        boolean delimiter = DELIMITERS.indexOf(character) >= 0;
        return alphanumeric || delimiter;
    }

    /**
     * Tells whether one character may stand in a field value or a reason phrase.
     *
     * @param character the character to read
     * @return whether it is a space, a tab, a visible character or obsolete text
     */
    static boolean valueCharacter(int character) {
        boolean visible = within(character, VISIBLE_FIRST, VISIBLE_LAST);
        boolean obsolete = within(character, OBSOLETE_FIRST, OBSOLETE_LAST);
        return blank((char) character) || visible || obsolete;
    }

    /**
     * Tells whether one character may stand in a request target, which is visible ASCII.
     *
     * @param character the character to read
     * @return whether it is a visible ASCII character
     */
    static boolean targetCharacter(int character) {
        return within(character, VISIBLE_FIRST, VISIBLE_LAST);
    }

    private static boolean within(int character, char first, char last) {
        return character >= first && character <= last;
    }

    private static boolean blank(char character) {
        return character == SPACE || character == TAB;
    }
}
