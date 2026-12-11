package eu.ciechanowiec.adocent.rule.citation.signal;

import java.math.BigInteger;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Whole amounts of money that quoted evidence writes in its source's own notation.
 *
 * <p>A source groups the digits of an amount with periods, spaces or commas, and may close it with a
 * zero fraction such as {@code ,00}, {@code .00} or {@code ,-}, as in {@code 121.301,00 zł},
 * {@code 50.000,- zł} or {@code $121,301.00}. Each of these states the same whole amount as
 * {@code 121 301 zł}, so it supports that amount in a claim. A number counts as an amount only beside
 * a currency, because a grouping period or a three-digit fraction without one can be a decimal or a
 * version. A non-zero fraction states no whole amount, so {@code 121.301,50 zł} supports none.
 *
 * @param text the verbatim quotation
 */
record QuotedAmounts(CharSequence text) {

    private static final String SPACES = " \\x{00A0}\\x{202F}";

    private static final String NUMBER = "(?<number>"
        + "\\p{Nd}{1,3}(?:\\.\\p{Nd}{3})+(?:,00|,-)?"
        + "|\\p{Nd}{1,3}(?:[" + SPACES + "]\\p{Nd}{3})+(?:,00|,-|\\.00)?"
        + "|\\p{Nd}{1,3}(?:,\\p{Nd}{3})+(?:\\.00)?"
        + "|\\p{Nd}+(?:,00|,-|\\.00)?)";

    private static final String BEFORE = "(?:[$\\x{20AC}\\x{00A3}]|(?:PLN|EUR|USD|GBP|CHF)\\h)";

    private static final String AFTER = "\\h?(?:z\\x{0142}|z\\x{0142}ot\\p{L}*|PLN|EUR|euro|USD|GBP|CHF|\\x{20AC})"
        + "(?![\\p{L}\\p{N}_])";

    private static final String BOUNDED = "(?<![\\p{L}\\p{N}_.,])" + NUMBER + "(?!\\p{N}|[.,]\\p{N})";

    private static final Pattern AMOUNT = Pattern.compile(
        "(?U)(?<before>" + BEFORE + "\\h?)?" + BOUNDED + "(?<after>(?=" + AFTER + "))?"
    );

    private static final Pattern FRACTION = Pattern.compile("(?:,00|,-|\\.00)$");

    private static final Pattern NOT_DIGIT = Pattern.compile("\\P{Nd}");

    /**
     * Gives every whole amount as the count it states.
     *
     * @return the amounts, each named as the integer count it equals, at the position of its digits
     */
    Stream<SignalMatch> counts() {
        return AMOUNT.matcher(this.text()).results()
            .filter(amount -> amount.start("before") >= 0 || amount.start("after") >= 0)
            .map(QuotedAmounts::count);
    }

    private static SignalMatch count(MatchResult amount) {
        String number = amount.group("number");
        String whole = NOT_DIGIT.matcher(FRACTION.matcher(number).replaceFirst("")).replaceAll("");
        return new SignalMatch(
            "count:" + new BigInteger(whole), amount.start("number"), amount.end("number") - amount.start("number")
        );
    }
}
