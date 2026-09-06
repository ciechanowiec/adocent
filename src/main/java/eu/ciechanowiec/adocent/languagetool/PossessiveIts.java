package eu.ciechanowiec.adocent.languagetool;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Possessive uses that LanguageTool's {@code ITS_TO_IT_S} patterns read as contractions.
 *
 * <p>The upstream rule is made of several separately numbered patterns. Its first pattern mistakes
 * {@code own} for the opening of a verb phrase in an ordinary {@code its own} noun phrase. Its fifth
 * pattern mistakes an adverb chunk followed by a noun for a clause, even though the token directly
 * after {@code its} carries a noun reading. The other patterns remain useful checks of contractions
 * such as {@code its because}, {@code its still sunny}, and {@code its impossible}.
 */
@UtilityClass
final class PossessiveIts {

    private static final String RULE = "ITS_TO_IT_S";

    private static final String ADVERB_PATTERN = "ITS_TO_IT_S[5]";

    private static final String OWN = "own";

    private static final String FIRST_PATTERN = "ITS_TO_IT_S[1]";

    /**
     * Keeps a match unless the analyzed token after {@code its} proves the possessive reading.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        if (!RULE.equals(match.getRule().getId())) {
            return true;
        }
        boolean contractible = next(match).map(token -> contractionPossible(match, token)).orElse(true);
        return !prepositional(match) && contractible;
    }

    /*
     * A preposition takes a noun phrase, and a past participle can modify its head: in its named
     * notice zone. No contraction of it is or it has can occupy that prepositional object.
     */
    private static boolean prepositional(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace())).toList();
        List<AnalyzedTokenReadings> after = tokens.stream()
            .filter(token -> token.getStartPos() >= match.getToPos()).toList();
        boolean governed = tokens.stream().filter(token -> token.getEndPos() <= match.getFromPos())
            .toList().reversed().stream().findFirst().filter(token -> token.hasPosTag("IN")).isPresent();
        return FIRST_PATTERN.equals(match.getRule().getFullId()) && governed && modifiedNoun(after);
    }

    private static boolean modifiedNoun(List<AnalyzedTokenReadings> after) {
        return after.size() > 1 && after.getFirst().hasPosTag("VBN")
            && after.get(1).hasPosTagStartingWith("NN");
    }

    private static boolean contractionPossible(RuleMatch match, AnalyzedTokenReadings token) {
        return !OWN.equalsIgnoreCase(token.getToken())
            && !(ADVERB_PATTERN.equals(match.getRule().getFullId())
                && token.hasPosTagStartingWith("NN"));
    }

    private static Optional<AnalyzedTokenReadings> next(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= match.getToPos())
            .findFirst();
    }
}
