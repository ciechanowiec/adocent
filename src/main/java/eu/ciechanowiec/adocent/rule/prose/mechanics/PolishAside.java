package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * A Polish relative clause enclosed in parentheses inside a complete sentence.
 *
 * <p>The clause opens with a form of który directly after the opening parenthesis and holds a word
 * the dictionary reads as a finite or past verb, so the parentheses enclose a statement about the
 * word before them rather than an abbreviation, a quantity or a notation. The host sentence ends
 * with a period or an exclamation mark and carries text after the closing parenthesis.
 *
 * @param text the sentence to read
 */
record PolishAside(String text) {

    private static final Pattern ASIDE = Pattern.compile(
        "(?<=\\p{L}\\s)(?<aside>\\((?<clause>któr\\p{L}+\\s[^()]+)\\))(?=\\s+\\p{L}[^()]*[.!]\\s*$)",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    /**
     * Finds the relative clauses the sentence encloses in parentheses.
     *
     * @return each aside, with its parentheses, in the group named {@code aside}
     */
    List<MatchResult> information() {
        return ASIDE.matcher(this.text()).results().filter(PolishAside::predicated).toList();
    }

    private static boolean predicated(MatchResult match) {
        return WORD.matcher(match.group("clause")).results().map(MatchResult::group).skip(1).anyMatch(
            word -> READINGS.of(word).stream().anyMatch(
                reading -> WordReadings.tagged(reading, "verb:fin") || WordReadings.tagged(reading, "verb:praet")
            )
        );
    }
}
