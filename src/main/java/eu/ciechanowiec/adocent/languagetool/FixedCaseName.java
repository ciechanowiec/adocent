package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A word written in the case the effective vocabulary fixes, which the Polish case rule reads as a name.
 *
 * <p>LanguageTool objects to a Polish word mixing capital and small letters, as a typing slip such as
 * pOlska does. A name such as AsciiDoc mixes them by design, and a single-word entry written in one
 * case states that the name has that one correct spelling. Any other case of the same word, and a word
 * the vocabulary accepts in either case, retains the finding.
 */
@UtilityClass
final class FixedCaseName {

    private static final String RULE = "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER";

    /**
     * Keeps a match unless the word it covers is written in the case the vocabulary fixes.
     *
     * @param wording    the sentence with non-author wording masked
     * @param vocabulary the effective document vocabulary
     * @param match      the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(String wording, Vocabulary vocabulary, RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || !vocabulary.fixes(wording.substring(match.getFromPos(), match.getToPos()).strip());
    }
}
