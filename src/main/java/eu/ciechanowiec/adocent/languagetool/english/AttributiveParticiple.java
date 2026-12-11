package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A past participle modifying the noun after it, read as a repetition of the gerund before it.
 *
 * <p>LanguageTool's first {@code REPEATED_VERBS} pattern reports two forms of one verb written side by
 * side, as in {@code he's not going go to Boston}. In {@code including included files} the two forms
 * do different work: {@code including} opens what is covered, and {@code included} describes the
 * files, as an adjective would. A gerund, a past participle and a noun written straight after the
 * participle settle that reading, because the noun is what the participle describes.
 *
 * <p>Two forms with no noun after them, as in {@code The script keeps including included.}, keep the
 * finding, as does a pair whose first word is no gerund, as in {@code I want wanted to go}, and the
 * pattern of the rule that follows {@code to}.
 */
@UtilityClass
final class AttributiveParticiple {

    private static final String PATTERN = "REPEATED_VERBS[1]";

    /**
     * Keeps a match unless its participle describes the noun written after it.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !attributive(match);
    }

    private static boolean attributive(RuleMatch match) {
        List<AnalyzedTokenReadings> pattern = PatternTokens.of(match);
        return participles(pattern) && nounAfter(match, pattern.getLast());
    }

    private static boolean participles(List<AnalyzedTokenReadings> pattern) {
        return pattern.size() == 2 && pattern.getFirst().hasPosTag("VBG") && pattern.getLast().hasPosTag("VBN");
    }

    private static boolean nounAfter(RuleMatch match, AnalyzedTokenReadings participle) {
        return Arrays.stream(match.getSentence().getTokensWithoutWhitespace())
            .filter(token -> token.getStartPos() >= participle.getEndPos())
            .findFirst()
            .filter(token -> token.hasPosTagStartingWith("NN"))
            .isPresent();
    }
}
