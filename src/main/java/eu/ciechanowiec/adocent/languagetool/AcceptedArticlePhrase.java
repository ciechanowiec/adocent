package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * An article-and-name phrase the effective vocabulary accepts exactly.
 *
 * <p>LanguageTool chooses between {@code a} and {@code an} from the spelling after the article, so
 * it can object to a name whose spoken opening differs from its written opening. An exact multiword
 * vocabulary entry such as {@code [Aa]n Nginx} records the two accepted written forms. Only
 * {@code EN_A_VS_AN} reads that declaration. A single-word name carries no article decision, and no
 * other grammar rule gains a vocabulary exemption.
 */
@UtilityClass
final class AcceptedArticlePhrase {

    private static final String RULE = "EN_A_VS_AN";

    /**
     * Keeps a match unless an exact vocabulary phrase contains the article finding.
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
