package eu.ciechanowiec.adocent.languagetool;

import java.util.Set;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A classification code read by a spelling rule as a misspelled word.
 *
 * <p>A code of one capital letter and one to three digits, with an optional decimal part of one or
 * two digits, such as {@code B05}, {@code B05.0}, {@code A82.9} or {@code W01}, is written exactly as
 * the classification fixes it. No dictionary holds it, and correcting it would change what it
 * identifies. A spelling objection to such a code is dropped. A word of several letters joined to
 * digits, such as {@code ICD10} or {@code Gardasil9}, keeps its objection, because such a word may
 * be a misspelling of a name written with a hyphen or a space.
 */
@UtilityClass
public final class ClassificationCode {

    private static final Set<String> SPELLERS = Set.of("MORFOLOGIK_RULE_EN_US", "MORFOLOGIK_RULE_PL_PL");

    private static final Pattern CODE = Pattern.compile("\\p{Lu}\\p{Nd}{1,3}(?:\\.\\p{Nd}{1,2})?\\*?");

    /**
     * Keeps a match unless it is a spelling objection to a classification code.
     *
     * @param written the sentence as the sources hold it
     * @param match   the LanguageTool match to judge, located on that sentence
     * @return whether the match remains a finding
     */
    public static boolean keeps(String written, RuleMatch match) {
        String word = written.substring(
            Math.min(match.getFromPos(), written.length()), Math.min(match.getToPos(), written.length())
        );
        return !SPELLERS.contains(match.getRule().getId()) || !CODE.matcher(word).matches();
    }
}
