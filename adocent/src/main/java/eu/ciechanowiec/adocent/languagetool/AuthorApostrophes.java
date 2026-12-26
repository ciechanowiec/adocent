package eu.ciechanowiec.adocent.languagetool;

import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * Apostrophe styles that occur together in author-written wording.
 *
 * <p>LanguageTool's consistency rule judges the complete sentence it reads. That sentence includes
 * citation quotes and other markup that the author-wording view masks, so an exact quote carrying a
 * typographic apostrophe can make a consistent ASCII apostrophe in prose look inconsistent. The
 * rule remains useful when both styles occur in the wording the author actually wrote for a reader.
 */
@UtilityClass
final class AuthorApostrophes {

    private static final String RULE = "EN_CONSISTENT_APOS";

    private static final int TYPEWRITER = '\'';

    private static final int TYPOGRAPHIC = 0x2019;

    /**
     * Keeps a consistency match only when author wording itself carries both apostrophe styles.
     *
     * @param wording the sentence with non-author wording masked
     * @param match   the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(String wording, RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || mixed(wording);
    }

    private static boolean mixed(String wording) {
        return wording.indexOf(TYPEWRITER) >= 0 && wording.indexOf(TYPOGRAPHIC) >= 0;
    }
}
