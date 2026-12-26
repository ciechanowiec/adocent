package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Language;
import java.math.BigInteger;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How the language of a document writes a plain decimal number.
 *
 * <p>English writes a decimal point and groups thousands with commas. Polish writes a decimal comma
 * and groups thousands with spaces. Both may group with a no-break space. A separator the language
 * does not use is never read in its place: a number the reading would have to guess at ends where
 * the language's own form ends, and the character after it then refuses the number, so a written
 * calculation holding it is not compared at all.
 *
 * <p>A Polish number grouped with ordinary spaces may also be read as several numbers, as a label
 * number followed by a quantity is. The notation therefore also keeps the reading that takes an
 * ordinary space as no group separator, so that a calculation is reported only when both readings
 * of it fail.
 *
 * @param pattern   the expression matching one number with an optional percent sign
 * @param separator the decimal separator of the language
 * @param separate  the expression matching one number that no ordinary space groups
 * @param language  the language that writes numbers this way
 */
record NumberNotation(Pattern pattern, char separator, Pattern separate, Language language) {

    /**
     * The notation of English: a decimal point, and thousands grouped with commas or no-break spaces.
     */
    static final NumberNotation ENGLISH = english(
        Pattern.compile(
            "(?<whole>\\d{1,3}(?:,\\d{3})+|\\d{1,3}(?:[\\u00A0\\u202F]\\d{3})+|\\d+)(?:\\.(?<fraction>\\d+))?"
                + "(?<percent>[ \\u00A0\\u202F]?%)?"
        )
    );

    /**
     * The notation of Polish: a decimal comma, and thousands grouped with spaces or no-break spaces.
     */
    static final NumberNotation POLISH = new NumberNotation(
        Pattern.compile(
            "(?<whole>\\d{1,3}(?:[ \\u00A0\\u202F]\\d{3})+|\\d+)(?:,(?<fraction>\\d+))?(?<percent>[ \\u00A0\\u202F]?%)?"
        ), ',',
        Pattern.compile(
            "(?<whole>\\d{1,3}(?:[\\u00A0\\u202F]\\d{3})+|\\d+)(?:,(?<fraction>\\d+))?(?<percent>[ \\u00A0\\u202F]?%)?"
        ), Language.POLISH
    );

    /*
     * What may not follow a number directly: a letter, a digit or an exponent mark, which make the
     * number part of a word, an identifier or a power, a per-mille sign, and a separator followed by
     * a digit, which makes it part of a version, a date or a number in another notation.
     */
    private static final Pattern ATTACHED = Pattern.compile("[\\p{L}\\p{N}^\\u2030\\u2031]|[.,]\\p{N}");

    /**
     * Gives the same notation with an ordinary space read as no group separator.
     *
     * @return the notation reading each space-separated group as a number of its own
     */
    NumberNotation separated() {
        return new NumberNotation(this.separate(), this.separator(), this.separate(), this.language());
    }

    /**
     * Tells whether the notation reads an ordinary space between digits as a group separator.
     *
     * @return whether a number written with ordinary spaces has a second reading
     */
    boolean spaced() {
        return !this.pattern().pattern().equals(this.separate().pattern());
    }

    /**
     * Reads the number written at a position.
     *
     * @param text the text to read
     * @param at   the index the number starts at
     * @return the number, absent when none starts there, when its integer part opens with a zero it
     *         does not need, or when something attached to it makes it part of a longer token
     */
    Optional<Operand> read(String text, int at) {
        Matcher number = this.pattern().matcher(text).region(at, text.length());
        if (!number.lookingAt() || attached(text, number.end())) {
            return Optional.empty();
        }
        String whole = number.group("whole").replaceAll("\\D", "");
        String fraction = Optional.ofNullable(number.group("fraction")).orElse("");
        boolean padded = whole.length() > 1 && whole.charAt(0) == '0';
        return padded ? Optional.empty() : Optional.of(
            new StatedNumber(
                number.group(), new ExactNumber(
                    new BigInteger(whole + fraction), BigInteger.TEN.pow(fraction.length())
                ),
                fraction.length(), number.start("percent") >= 0
            ).at(number.end())
        );
    }

    /**
     * Tells whether the character at a position attaches to what stands before it.
     *
     * @param text the text to read
     * @param at   the index just past a number or a closing parenthesis
     * @return whether a letter, a digit or another attached mark stands there
     */
    static boolean attached(String text, int at) {
        return ATTACHED.matcher(text).region(at, text.length()).lookingAt();
    }

    private static NumberNotation english(Pattern pattern) {
        return new NumberNotation(pattern, '.', pattern, Language.ENGLISH);
    }
}
