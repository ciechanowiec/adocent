package eu.ciechanowiec.adocent.languagetool;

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
        return !prepositional(match) && contractible;
    }

    /*
     * A preposition takes a noun phrase, and a past participle can modify its head: in its named
     * notice zone. A coordinator joins such a phrase to the noun phrase before it, as in an item and
     * its directly attached list, and an adverb may grade the participle. The tagger also reads an
     * adverb such as directly as a conjunction, so the pattern expecting a conjunction after its reads
     * it as well. No contraction of it is or it has can occupy that noun phrase, while a participle no
     * noun follows, as in and its directly finished, still leaves the contraction possible.
     */
    private static boolean prepositional(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace())).toList();
        List<AnalyzedTokenReadings> after = tokens.stream()
            .filter(token -> token.getStartPos() >= PatternTokens.end(match)).toList();
        boolean governed = tokens.stream().filter(token -> token.getEndPos() <= PatternTokens.start(match))
            .toList().reversed().stream().findFirst().filter(PossessiveIts::governing).isPresent();
        return MODIFIED_PATTERNS.contains(match.getRule().getFullId()) && governed && modifiedNoun(after);
    }

    private static boolean governing(AnalyzedTokenReadings token) {
        return token.hasPosTag("IN") || COORDINATORS.contains(token.getToken().toLowerCase(Locale.ROOT));
    }

    private static boolean modifiedNoun(List<AnalyzedTokenReadings> after) {
        List<AnalyzedTokenReadings> modifier = after.stream()
            .dropWhile(token -> token.hasPosTagStartingWith("RB") && !token.hasPosTag("VBN"))
            .toList();
        return modifier.size() > 1 && modifier.getFirst().hasPosTag("VBN")
            && modifier.get(1).hasPosTagStartingWith("NN");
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
