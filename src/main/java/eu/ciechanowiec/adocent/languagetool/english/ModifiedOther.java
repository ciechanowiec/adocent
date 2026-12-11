package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A past participle after {@code other} that describes the plural noun following it.
 *
 * <p>LanguageTool's {@code SEVERAL_OTHER} rule reports {@code all}, {@code many} or {@code several}
 * followed by {@code other} and a verb, as in {@code Several other quoted.}, where {@code others} was
 * meant. A past participle carries a verb reading too, so the rule also reports {@code all other
 * quoted characters}, where the participle describes the noun after it and the noun is present. A
 * participle no plural noun follows keeps the finding.
 */
@UtilityClass
final class ModifiedOther {

    private static final String RULE = "SEVERAL_OTHER";

    private static final List<String> PLURAL = List.of("NNS", "NNPS");

    /**
     * Keeps the finding unless a participle and the plural noun it describes follow {@code other}.
     *
     * @param match the original upstream match
     * @return whether the finding remains justified by the available tokens
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !modified(match);
    }

    private static boolean modified(RuleMatch match) {
        List<AnalyzedTokenReadings> after = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= PatternTokens.end(match)).toList();
        return after.size() > 1 && after.getFirst().hasPosTag("VBN")
            && PLURAL.stream().anyMatch(after.get(1)::hasPosTag);
    }
}
