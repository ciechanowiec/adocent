package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Temporal {@code later} modifying a plural noun that the upstream rule also reads as a verb.
 *
 * <p>The upstream exception depends on noun-phrase chunk tags that technical sentences often lack.
 * An adjectival reading of later, a plural noun, and a following predicate independently establish
 * the temporal construction. A preposition can instead introduce the noun phrase, closed by its next
 * predicate, punctuation, or preposition. These boundaries keep the second-item correction active
 * where later stands alone as the subject, including {@code the later works fine}.
 */
@UtilityClass
final class LaterNounPhrase {

    private static final String PATTERN = "THE_LATER_LATTER[1]";

    private static final int CONTEXT = 3;

    private static final List<String> PLURAL_PREDICATE = List.of("VBD", "VBP", "MD");

    /**
     * Keeps a correction unless the available tokens establish a temporal noun phrase.
     *
     * @param match the original upstream match and its analyzed sentence
     * @return whether the correction remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !temporal(match);
    }

    private static boolean temporal(RuleMatch match) {
        List<AnalyzedTokenReadings> pattern = PatternTokens.of(match);
        if (pattern.size() != CONTEXT) {
            return false;
        }
        boolean nominal = adjectival(pattern.get(1)) && pattern.getLast().hasPosTag("NNS");
        return nominal && after(match, pattern.getLast()).stream().findFirst()
            .filter(token -> completed(match, pattern.getFirst(), token)).isPresent();
    }

    private static boolean completed(
        RuleMatch match, AnalyzedTokenReadings determiner, AnalyzedTokenReadings next
    ) {
        boolean prepositional = introduced(match, determiner) && boundary(next);
        return pluralPredicate(next) || prepositional;
    }

    private static boolean adjectival(AnalyzedTokenReadings token) {
        return token.hasPosTagStartingWith("JJ") && !token.hasPosTagStartingWith("RB") && !token.hasPosTag("RP");
    }

    private static boolean pluralPredicate(AnalyzedTokenReadings token) {
        return !token.hasPosTagStartingWith("RB") && PLURAL_PREDICATE.stream().anyMatch(token::hasPosTag);
    }

    private static boolean introduced(RuleMatch match, AnalyzedTokenReadings determiner) {
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, determiner);
        return !before.isEmpty() && before.getLast().hasPosTag("IN") && !before.getLast().hasPosTag("CC");
    }

    private static boolean boundary(AnalyzedTokenReadings token) {
        boolean punctuation = token.hasPosTag("PCT") || token.hasPosTag("SENT_END");
        boolean continuation = token.hasPosTag("IN") || token.hasPosTag("VBZ") || pluralPredicate(token);
        return punctuation || continuation;
    }

    private static List<AnalyzedTokenReadings> after(RuleMatch match, AnalyzedTokenReadings head) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= head.getEndPos()).toList();
    }
}
