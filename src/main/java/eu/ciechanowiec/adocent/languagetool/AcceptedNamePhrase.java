package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A name the effective vocabulary accepts exactly, and the rules that read it as one.
 *
 * <p>LanguageTool chooses between {@code a} and {@code an} from the spelling after the article.
 * It can object to a name whose spoken opening differs from its written one. An exact multiword
 * vocabulary entry records the accepted article and name together. A single-word name establishes
 * no article choice, and other grammar rules retain their independent scope.
 */
@UtilityClass
final class AcceptedNamePhrase {

    private static final String RULE = "EN_A_VS_AN";

    /**
     * Keeps a match unless an exact vocabulary phrase contains it.
     *
     * @param wording    the sentence with non-author wording masked
     * @param vocabulary the effective document vocabulary
     * @param match      the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(String wording, Vocabulary vocabulary, RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || vocabulary.outsideName(wording, match.getFromPos(), match.getToPos());
    }
}
