package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A modifier agreeing with the head before its coordinated genitive complements.
 *
 * <p>The scan crosses only genitive nouns and conjunctions. Punctuation, a preposition or another
 * part of speech ends it. The head beyond the complements must agree with the modifier.
 */
@UtilityClass
final class GenitiveModifier {

    private static final String RULE = "SUBST_ADJ_UNIFY";

    private static final int MINIMUM_CHAIN = 3;

    /**
     * Keeps a finding unless the modifier agrees with the head of a coordinated genitive chain.
     *
     * @param match the upstream match in sentence coordinates
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !attached(match);
    }

    private static boolean attached(RuleMatch match) {
        List<AnalyzedTokenReadings> words = MarkedTokens.of(match);
        return words.size() == 2 && attached(match, words.getLast());
    }

    private static boolean attached(RuleMatch match, AnalyzedTokenReadings modifier) {
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, modifier).reversed();
        List<AnalyzedTokenReadings> chain = before.stream()
            .takeWhile(token -> genitive(token) || conjunction(token)).toList();
        return complete(chain) && before.size() > chain.size()
            && agrees(before.get(chain.size()), modifier);
    }

    private static boolean complete(List<AnalyzedTokenReadings> chain) {
        return chain.size() >= MINIMUM_CHAIN && genitive(chain.getFirst()) && genitive(chain.getLast())
            && chain.stream().anyMatch(GenitiveModifier::conjunction);
    }

    private static boolean genitive(AnalyzedTokenReadings token) {
        return PolishForm.of(token.getToken()).stream().filter(PolishForm::noun)
            .anyMatch(form -> form.cases().contains("gen"));
    }

    private static boolean conjunction(AnalyzedTokenReadings token) {
        return new WordReadings(Language.POLISH).of(token.getToken()).stream()
            .anyMatch(reading -> WordReadings.tagged(reading, "conj"));
    }

    private static boolean agrees(AnalyzedTokenReadings head, AnalyzedTokenReadings modifier) {
        return PolishForm.of(head.getToken()).stream().filter(PolishForm::noun)
            .anyMatch(
                noun -> PolishForm.of(modifier.getToken()).stream().filter(PolishForm::modifier)
                    .anyMatch(form -> PolishForm.agree(noun, form))
            );
    }
}
