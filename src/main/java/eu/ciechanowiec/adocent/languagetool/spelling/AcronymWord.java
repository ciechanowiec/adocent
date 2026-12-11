package eu.ciechanowiec.adocent.languagetool.spelling;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * An acronym read by a spelling rule as a misspelled word or by the Polish abbreviation rule as an
 * abbreviation lacking its period.
 *
 * <p>An acronym such as {@code AED}, {@code NIMH}, or {@code rTMS} is a word no dictionary holds,
 * so a spelling rule objects to it as a misspelling. Whether an acronym needs its full name is the
 * question the acronym check answers, and it already reports the word that needs one. A spelling
 * objection to a word of two to six capitals, which may take a closing {@code s} or open with one
 * small letter, is therefore dropped, unless the word written in lowercase is a word the dictionary
 * knows. Such a word, as {@code hOUSE} for {@code house}, is a word typed in the wrong case.
 *
 * <p>The Polish abbreviation rule reads an acronym such as {@code POZ} as the abbreviation
 * {@code poz.} and asks for its period. A Polish acronym is written without one, so the rule is not
 * kept for a word written all in capitals.
 */
@UtilityClass
public final class AcronymWord {

    private static final Set<String> SPELLERS = Set.of("MORFOLOGIK_RULE_EN_US", "MORFOLOGIK_RULE_PL_PL");

    private static final String ABBREVIATION = "SKROTY_Z_KROPKA";

    private static final Pattern ACRONYM = Pattern.compile("\\p{Ll}?\\p{Lu}{2,6}s?");

    private static final Pattern CAPITALS = Pattern.compile("\\p{Lu}{2,}");

    /**
     * Keeps a match unless it is a spelling or abbreviation objection to an acronym.
     *
     * @param written the sentence as the sources hold it
     * @param match   the LanguageTool match to judge, located on that sentence
     * @return whether the match remains a finding
     */
    public static boolean keeps(String written, RuleMatch match) {
        String word = written.substring(
            Math.min(match.getFromPos(), written.length()), Math.min(match.getToPos(), written.length())
        );
        String rule = match.getRule().getId();
        if (ABBREVIATION.equals(rule)) {
            return !CAPITALS.matcher(word).matches();
        }
        return !SPELLERS.contains(rule) || !ACRONYM.matcher(word).matches()
            || known((SpellingCheckRule) match.getRule(), word.toLowerCase(Locale.ROOT));
    }

    private static boolean known(SpellingCheckRule speller, String word) {
        try {
            return !speller.isMisspelled(word);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot check the spelling of " + word, exception);
        }
    }
}
