package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Possessive uses that LanguageTool's {@code ITS_TO_IT_S} patterns read as contractions.
 *
 * <p>The upstream rule is made of several separately numbered patterns. Its first pattern mistakes
 * {@code own} for the opening of a verb phrase in an ordinary {@code its own} noun phrase, and it
 * follows a statistical chunker that opens a verb phrase at a modifier, such as {@code recorded} or
 * {@code content-language}, depending on words elsewhere in the sentence. Its fifth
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

    private static final String CONJUNCTION_PATTERN = "ITS_TO_IT_S[2]";

    private static final Set<String> MODIFIED_PATTERNS = Set.of(FIRST_PATTERN, CONJUNCTION_PATTERN, ADVERB_PATTERN);

    private static final Set<String> COORDINATORS = Set.of("and", "or");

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
        return !nominal(match) && contractible;
    }

    /*
     * The words around the phrase help decide between the two readings. A preposition takes a noun phrase,
     * and a coordinator joins one to the noun phrase before it, as in an item and its directly attached
     * list. No contraction can occupy such a phrase.
     */
    private static boolean nominal(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace())).toList();
        List<AnalyzedTokenReadings> following = tokens.stream()
            .filter(token -> token.getStartPos() >= PatternTokens.end(match)).toList();
        boolean governed = tokens.stream().filter(token -> token.getEndPos() <= PatternTokens.start(match))
            .toList().reversed().stream().findFirst().filter(PossessiveIts::governing).isPresent();
        return MODIFIED_PATTERNS.contains(match.getRule().getFullId())
            && new PossessivePhrase(following, governed).proven();
    }

    private static boolean governing(AnalyzedTokenReadings token) {
        return token.hasPosTag("IN") || COORDINATORS.contains(token.getToken().toLowerCase(Locale.ROOT));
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
            .filter(token -> token.getStartPos() >= PatternTokens.end(match))
            .findFirst();
    }
}
