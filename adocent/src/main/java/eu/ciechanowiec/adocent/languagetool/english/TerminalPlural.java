package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A final plural noun mistaken for an absent noun because it also carries a sentence-end tag.
 */
@UtilityClass
final class TerminalPlural {

    private static final String RULE = "SEVERAL_OTHER";

    private static final List<String> PLURAL = List.of("NNS", "NNPS");

    /**
     * Keeps the finding unless the next and final token supplies the plural noun it claims is absent.
     *
     * @param match the original upstream match
     * @return whether the finding remains justified by the available tokens
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !terminalPlural(match);
    }

    private static boolean terminalPlural(RuleMatch match) {
        List<AnalyzedTokenReadings> after = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= match.getToPos()).toList();
        return after.size() == 1 && after.getFirst().hasPosTag("SENT_END")
            && PLURAL.stream().anyMatch(after.getFirst()::hasPosTag);
    }
}
