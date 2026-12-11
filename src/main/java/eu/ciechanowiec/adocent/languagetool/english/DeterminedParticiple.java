package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A determined participle and noun mistaken for a verb requiring a passive infinitive.
 *
 * <p>The upstream {@code NEEDS_FIXED} rule targets {@code needs fixed}, suggesting {@code to be fixed}.
 * Its exception for {@code the required output} depends on a noun-phrase end chunk. In {@code Save a
 * required output with the sample files}, the chunker extends the phrase through {@code with}.
 * A determiner directly before a past participle and a noun directly after it establish the same
 * attributive construction without that unreliable chunk boundary. No particular noun is exempted.
 */
@UtilityClass
final class DeterminedParticiple {

    /**
     * Keeps a match unless a determiner establishes the participle as a noun modifier.
     *
     * @param match the original match, before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !"NEEDS_FIXED[1]".equals(match.getRule().getFullId()) || !attributive(match);
    }

    private static boolean attributive(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = PatternTokens.of(match);
        boolean nominal = tokens.size() == 2 && tokens.getFirst().hasPosTag("VBN")
            && tokens.getLast().hasPosTagStartingWith("NN");
        return nominal && determined(match, tokens.getFirst());
    }

    private static boolean determined(RuleMatch match, AnalyzedTokenReadings participle) {
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, participle);
        return !before.isEmpty() && (before.getLast().hasPosTag("DT") || before.getLast().hasPosTag("PRP$"));
    }
}
