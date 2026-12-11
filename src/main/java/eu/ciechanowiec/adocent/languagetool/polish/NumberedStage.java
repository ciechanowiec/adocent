package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A Roman numeral naming a Polish stage, followed by a preposition rather than a century abbreviation.
 */
@UtilityClass
final class NumberedStage {

    private static final String RULE = "SKROTY_Z_KROPKA";

    private static final String PREPOSITION = "w";

    private static final Pattern ROMAN = Pattern.compile("[IVXLCDM]+");

    private static final int CONTEXT = 2;

    /**
     * Keeps abbreviation findings except for w immediately following a Roman-numbered stage.
     *
     * @param match the upstream finding with its analyzed sentence
     * @return whether the finding still applies
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !stage(match);
    }

    private static boolean stage(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        if (marked.size() != 1 || !PREPOSITION.equals(marked.getFirst().getToken())) {
            return false;
        }
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, marked.getFirst());
        return before.size() >= CONTEXT && ROMAN.matcher(before.getLast().getToken()).matches()
            && before.get(before.size() - CONTEXT).getReadings().stream()
                .anyMatch(reading -> "etap".equals(reading.getLemma()));
    }
}
