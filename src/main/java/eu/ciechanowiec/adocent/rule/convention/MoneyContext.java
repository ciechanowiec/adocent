package eu.ciechanowiec.adocent.rule.convention;

import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * The currency that makes a number beside it an amount of money.
 *
 * <p>A currency symbol or code stands directly before the number, as in {@code $5,000} or
 * {@code EUR 8,400}. A symbol, a code or the name of the currency stands directly after it, as in
 * {@code 7000 zł}, {@code 50 000 złotych} or {@code 12,000 dollars}, and a magnitude word may stand
 * between them, as in {@code 3,5 mln zł}. A name is read in every Polish case. A number with none of
 * these beside it may be a year, an identifier or a version, so it counts as no amount.
 */
@UtilityClass
final class MoneyContext {

    private static final String SYMBOL = "[$\\u20AC\\u00A3]";

    private static final String CODE = "(?:PLN|EUR|USD|GBP|CHF)";

    private static final String NAME = "(?:z\\u0142|z\\u0142ot\\p{L}*|groszy|euro|dolar\\p{L}*|dollars?|euros?"
        + "|pounds?|funt\\p{L}*|frank\\p{L}*)";

    private static final String MAGNITUDE = "(?:tys\\.|mln|mld|thousand|million|billion)";

    private static final String END = "(?![\\p{L}\\p{N}_])";

    private static final Pattern BEFORE = Pattern.compile("(?:" + SYMBOL + "|" + CODE + "\\h)\\h?$");

    private static final Pattern MARK_AFTER = Pattern.compile(
        "\\h?(?:" + MAGNITUDE + "\\h)?(?:" + SYMBOL + "|" + CODE + END + ")"
    );

    private static final Pattern AFTER = Pattern.compile(
        "\\h?(?:" + MAGNITUDE + "\\h)?(?:" + SYMBOL + "|(?:" + CODE + "|" + NAME + ")" + END + ")"
    );

    /**
     * Says whether a currency stands beside a number.
     *
     * @param text  the wording holding the number
     * @param start the index the number starts at
     * @param end   the index just past the number
     * @return whether a symbol or a code precedes it, or a symbol, a code or a name follows it
     */
    static boolean money(String text, int start, int end) {
        return marked(text, start, end) || AFTER.matcher(text).region(end, text.length()).lookingAt();
    }

    /**
     * Says whether a currency symbol or code stands beside a number.
     *
     * <p>A currency name after a year can name a value in money of that year, as in {@code 2001
     * dollars}, so only a symbol or a code marks a four-digit number as an amount by itself.
     *
     * @param text  the wording holding the number
     * @param start the index the number starts at
     * @param end   the index just past the number
     * @return whether a symbol or a code precedes or follows it
     */
    static boolean marked(String text, int start, int end) {
        return BEFORE.matcher(text.substring(0, start)).find()
            || MARK_AFTER.matcher(text).region(end, text.length()).lookingAt();
    }
}
