package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * An exact accepted name whose internal capitals resemble a Polish acronym with an ending.
 *
 * <p>The acronym-ending spelling rule must preserve a complete vocabulary entry. Accepting only
 * the base acronym, a prefix, or a differently cased name does not accept the written form. Other
 * grammar rules retain their independent scope.
 */
@UtilityClass
final class AcronymNameSpelling {

    private static final String RULE = "SKROTOWCE_BEZ_DYWIZU";

    /**
     * Keeps an acronym-ending finding outside complete accepted spellings.
     *
     * @param wording    the author wording with non-author text masked
     * @param vocabulary the effective document vocabulary
     * @param match      the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(String wording, Vocabulary vocabulary, RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || vocabulary.outsideSpelling(wording, match.getFromPos(), match.getToPos());
    }
}
