package eu.ciechanowiec.adocent.languagetool.spelling;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * A prefix whose hyphen stands for the ending it shares with the next compound.
 *
 * <p>Polish writes the shared ending of two coordinated compounds once, as in
 * {@code chloro- i fluoropochodnych}, where {@code chloro-} stands for {@code chloropochodnych}, and
 * English does the same, as in {@code chloro- and fluorocarbons}. The spelling rule reads the prefix
 * as a word on its own and objects to it when no dictionary holds it as one. The objection is dropped
 * when the prefix is followed by a hyphen, a conjunction of its language ({@code i}, {@code lub} or
 * {@code oraz} in Polish, {@code and} or {@code or} in English), and a word the dictionary accepts,
 * and when the prefix with an ending of that word is a word the dictionary accepts as well. The ending
 * is at least four letters long, and it may be the whole word: a dictionary may hold no
 * {@code chlorocarbons}, but it holds {@code chlorofluorocarbons}, which shows {@code chloro} opening a
 * compound. A misspelled
 * prefix, as in {@code chlorro- i fluoropochodnych} or {@code chlro- and fluorocarbons}, completes to
 * no word and keeps its objection, and so does a prefix before a misspelled compound. The sentence is
 * read as a reader is shown it, so a prefix or a compound written as the text of a link is read as its
 * words.
 */
@UtilityClass
public final class SuspendedPrefix {

    private static final Map<String, Pattern> COORDINATED = Map.of(
        "MORFOLOGIK_RULE_PL_PL", Pattern.compile("-\\s+(?:i|lub|oraz)\\s+(\\p{L}+)"),
        "MORFOLOGIK_RULE_EN_US", Pattern.compile("-\\s+(?:and|or)\\s+(\\p{L}+)")
    );

    private static final Pattern PREFIX = Pattern.compile("\\p{L}+");

    private static final int ENDING = 4;

    /**
     * Keeps a match unless it is a spelling objection to a prefix standing for a shared ending.
     *
     * @param shown the sentence as a reader is shown it
     * @param match the LanguageTool match to judge, located on that sentence
     * @return whether the match remains a finding
     */
    public static boolean keeps(String shown, RuleMatch match) {
        int until = Math.min(match.getToPos(), shown.length());
        String prefix = shown.substring(Math.min(match.getFromPos(), until), until);
        return Optional.ofNullable(COORDINATED.get(match.getRule().getId()))
            .filter(_ -> PREFIX.matcher(prefix).matches())
            .map(conjunction -> conjunction.matcher(shown).region(until, shown.length()))
            .filter(Matcher::lookingAt)
            .filter(coordinated -> completed((SpellingCheckRule) match.getRule(), prefix, coordinated.group(1)))
            .isEmpty();
    }

    private static boolean completed(SpellingCheckRule speller, String prefix, String compound) {
        return known(speller, compound) && IntStream.rangeClosed(0, compound.length() - ENDING)
            .mapToObj(compound::substring)
            .anyMatch(ending -> known(speller, prefix + ending));
    }

    private static boolean known(SpellingCheckRule speller, String word) {
        try {
            return !speller.isMisspelled(word);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot check the spelling of " + word, exception);
        }
    }
}
