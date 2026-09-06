package eu.ciechanowiec.adocent.languagetool;

import java.util.Arrays;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * A plural noun followed by a preposition rather than by something it possesses.
 *
 * <p>The upstream apostrophe rule trusts a noun chunk that can end in {@code without}. A
 * preposition carrying no noun reading cannot be the possessed head of that chunk.
 */
@UtilityClass
final class NonpossessivePlural {

    private static final String RULE = "APOSTROPHE_S";

    /**
     * Keeps missing possessives unless the following token is unambiguously prepositional.
     *
     * @param match the upstream match
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || Optional.ofNullable(match.getSentence()).stream()
                .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
                .filter(token -> token.getStartPos() >= match.getToPos())
                .findFirst()
                .filter(token -> token.hasPosTag("IN") && !token.hasPosTagStartingWith("NN"))
                .isEmpty();
    }
}
