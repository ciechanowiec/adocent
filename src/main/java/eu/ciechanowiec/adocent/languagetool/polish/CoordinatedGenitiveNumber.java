package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * Coordinated counted nouns that share a genitive preposition.
 *
 * <p>The upstream numeral rule recognizes a preposition immediately before a count but loses its
 * scope across another counted noun and a conjunction. An uninterrupted sequence of integer counts,
 * genitive nouns and coordinating conjunctions establishes that scope. Dictionary tags establish
 * the word roles. Punctuation, an unknown word or a new clause leaves the upstream finding intact.
 */
@UtilityClass
final class CoordinatedGenitiveNumber {

    private static final String RULE = "SKLADNIA_LICZEBNIKA";

    private static final String INTEGER = "(?:[0-9]{1,3}(?:[ \\x{00A0}\\x{202F}][0-9]{3})+|[0-9]+)";

    private static final String ITEM = INTEGER + "\\h+(?<noun>\\p{L}+)\\h+(?<conjunction>\\p{L}+)\\h+";

    private static final Pattern PRECEDING_ITEMS = Pattern.compile(ITEM);

    private static final Pattern GOVERNED_COUNTS = Pattern.compile(
        "(?<![\\p{L}\\p{N}_./'-])(?<governor>\\p{L}+)\\h+(?<items>(?:" + ITEM + ")+)"
            + INTEGER + "\\h+$"
    );

    /**
     * Keeps the match unless a shared genitive preposition governs the reported noun.
     *
     * @param match the upstream match before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !governed(match);
    }

    private static boolean governed(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .map(sentence -> sentence.getText().substring(0, PatternTokens.start(match)))
            .stream()
            .flatMap(prefix -> GOVERNED_COUNTS.matcher(prefix).results())
            .anyMatch(CoordinatedGenitiveNumber::coordinated);
    }

    private static boolean coordinated(MatchResult counts) {
        return tagged(counts.group("governor"), "prep:gen")
            && PRECEDING_ITEMS.matcher(counts.group("items")).results()
                .allMatch(CoordinatedGenitiveNumber::genitiveItem);
    }

    private static boolean genitiveItem(MatchResult item) {
        String noun = item.group("noun");
        boolean genitive = tagged(noun, "subst:sg:gen") || tagged(noun, "subst:pl:gen");
        return genitive && tagged(item.group("conjunction"), "conj");
    }

    private static boolean tagged(String word, String prefix) {
        return new WordReadings(Language.POLISH).of(word).stream()
            .anyMatch(reading -> WordReadings.tagged(reading, prefix));
    }
}
