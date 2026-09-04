package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A name the effective vocabulary accepts exactly, and the rules that read it as one.
 *
 * <p>Two LanguageTool rules judge a word by what it usually does rather than by what the name it
 * belongs to needs. LanguageTool chooses between {@code a} and {@code an} from the spelling after the
 * article, so it objects to a name whose spoken opening differs from its written one, which an exact
 * entry such as {@code [Aa]n Nginx} records the accepted written forms of. It also reads a word that
 * an author usually writes as filler as filler wherever it stands, so it objects to the opening word
 * of a name such as {@code Really Simple Security}, which the author did not choose and cannot drop.
 *
 * <p>A finding of either rule lying wholly inside an exact multiword entry is therefore omitted. A
 * single-word name states neither an article choice nor a name to stand inside, and no other grammar
 * rule reads an exact vocabulary phrase.
 */
@UtilityClass
final class AcceptedNamePhrase {

    private static final Set<String> RULES = Set.of("EN_A_VS_AN", "TIRED_INTENSIFIERS");

    /**
     * Keeps a match unless an exact vocabulary phrase contains it.
     *
     * @param wording    the sentence with non-author wording masked
     * @param vocabulary the effective document vocabulary
     * @param match      the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(String wording, Vocabulary vocabulary, RuleMatch match) {
        return !RULES.contains(match.getRule().getId())
            || vocabulary.outsideName(wording, match.getFromPos(), match.getToPos());
    }
}
