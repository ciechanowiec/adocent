package eu.ciechanowiec.adocent.rule.citation.signal;

import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Immediate fractional, signed or indefinite forms that aren't complete cardinal integers.
 *
 * <p>Ordinary bounds and approximations retain the existing count-occurrence check. Their
 * semantics are outside cardinal equivalence, just like the relationship of a count to its noun.
 *
 * @param text the original wording surrounding a complete cardinal expression
 */
record CountContext(String text) {

    private static final Pattern BEFORE = Pattern.compile(
        "(?iuU)(?:\\b(?:several|some|many|few|half|quarter|minus|plus|point|przecinek|"
            + "kilka|kilku|kilkadziesiąt|kilkaset|parę|paru|wiele|wielu|pół|ćwierć)(?:\\h+(?:a|an))?\\h+"
            + "|[-+±])$"
    );

    private static final Pattern AFTER = Pattern.compile(
        "(?iuU)^(?:\\h+(?:and a half|and a quarter|i pół|i ćwierć|point|przecinek)\\b|\\h*/\\h*\\p{N})"
    );

    String qualification(int from, int until) {
        String before = BEFORE.matcher(this.text().substring(0, from)).results()
            .map(MatchResult::group).findFirst().orElse("");
        String after = AFTER.matcher(this.text().substring(until)).results()
            .map(MatchResult::group).findFirst().orElse("");
        return before + after;
    }

    boolean modifier(int from, int until) {
        boolean before = from > 0 && this.text().charAt(from - 1) == '-';
        boolean after = until < this.text().length() && this.text().charAt(until) == '-';
        return before || after;
    }
}
