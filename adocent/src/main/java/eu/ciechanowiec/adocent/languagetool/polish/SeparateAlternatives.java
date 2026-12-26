package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A pair of prepositional alternatives followed by a separate pair of infinitive actions.
 *
 * <p>The repeated conjunction connects different grammatical groups. A third occurrence, missing
 * prepositional objects or alternatives of the same kind keep the upstream punctuation finding.
 */
@UtilityClass
final class SeparateAlternatives {

    private static final String RULE = "BRAK_PRZECINKA_ANI[1]";

    private static final int TWO_ALTERNATIVES = 2;

    private static final int SHORTEST = 5;

    /**
     * Keeps a match unless the first conjunction joins prepositional objects and the second actions.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getFullId()) || !separated(match);
    }

    private static boolean separated(RuleMatch match) {
        List<AnalyzedTokenReadings> pattern = PatternTokens.of(match);
        if (pattern.size() < SHORTEST) {
            return false;
        }
        AnalyzedTokenReadings first = pattern.getFirst();
        AnalyzedTokenReadings last = pattern.getLast();
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, first);
        List<AnalyzedTokenReadings> after = MarkedTokens.after(match, last);
        boolean places = prepositionalEnd(before) && prepositionalStart(pattern.subList(1, pattern.size()));
        boolean actions = infinitive(pattern.get(pattern.size() - TWO_ALTERNATIVES))
            && after.stream().findFirst().filter(SeparateAlternatives::infinitive).isPresent();
        boolean paired = pattern.stream().filter(token -> first.getToken().equalsIgnoreCase(token.getToken()))
            .count() == TWO_ALTERNATIVES;
        return paired && places && actions;
    }

    private static boolean prepositionalEnd(List<AnalyzedTokenReadings> tokens) {
        return tokens.size() >= TWO_ALTERNATIVES
            && tokens.get(tokens.size() - TWO_ALTERNATIVES).hasPosTagStartingWith("prep:")
            && tokens.getLast().hasPosTagStartingWith("subst:");
    }

    private static boolean prepositionalStart(List<AnalyzedTokenReadings> tokens) {
        return tokens.size() >= TWO_ALTERNATIVES && tokens.getFirst().hasPosTagStartingWith("prep:")
            && tokens.get(1).hasPosTagStartingWith("subst:");
    }

    private static boolean infinitive(AnalyzedTokenReadings token) {
        return token.hasPosTagStartingWith("verb:inf:");
    }
}
