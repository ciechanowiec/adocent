package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A grouped integer whose preceding preposition requires the genitive noun reported by LanguageTool.
 *
 * <p>The upstream numeral rule accepts a genitive preposition immediately before a number. Spaces
 * separating thousands leave only the last group beside the noun and hide that preposition. The
 * complete numeric expression and the dictionary reading of its governor establish the same case
 * requirement without changing the sentence or its source positions.
 */
@UtilityClass
final class GroupedGenitiveNumber {

    private static final String RULE = "SKLADNIA_LICZEBNIKA";

    private static final String GENITIVE_PREPOSITION = "prep:gen";

    private static final Pattern GOVERNED_NUMBER = Pattern.compile(
        "(?<![\\p{L}\\p{N}_./'-])(?<governor>\\p{L}+)\\h+"
            + "[0-9]{1,3}(?:[ \\x{00A0}\\x{202F}][0-9]{3})+\\h+$"
    );

    /**
     * Keeps the match unless the full grouped number follows a genitive preposition.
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
            .flatMap(prefix -> GOVERNED_NUMBER.matcher(prefix).results())
            .map(found -> found.group("governor"))
            .anyMatch(
                word -> new WordReadings(Language.POLISH).of(word).stream()
                    .anyMatch(reading -> WordReadings.tagged(reading, GENITIVE_PREPOSITION))
            );
    }
}
