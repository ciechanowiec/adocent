package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A Polish cause standing at the start of a range, read as no reason given for something.
 *
 * <p>LanguageTool's {@code PRZYCZYNA_DO} objects to {@code przyczyna do} meaning a reason for something,
 * as in {@code uczyń przyczyną do przyjrzenia się}, where Polish wants {@code przyczyna czegoś}. A range
 * from a cause to its effect, as in {@code od przyczyny do skutku}, pairs {@code od} with {@code do} and
 * gives no reason, so the cause opened by {@code od} keeps no finding.
 */
@UtilityClass
final class RangedCause {

    private static final String RULE = "PRZYCZYNA_DO";

    private static final String FROM = "od";

    /**
     * Keeps a match unless its cause opens a range with od.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !ranged(match);
    }

    private static boolean ranged(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        List<AnalyzedTokenReadings> before = marked.isEmpty()
            ? List.of() : MarkedTokens.before(match, marked.getFirst());
        return !before.isEmpty() && FROM.equalsIgnoreCase(before.getLast().getToken());
    }
}
