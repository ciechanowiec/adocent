package eu.ciechanowiec.adocent.languagetool;

import java.util.List;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A number and one lowercase letter closed by a period, which designates an inserted unit of text.
 *
 * <p>LanguageTool's {@code LICZEBNIKI} reads a number written with a letter after it as an ordinal
 * number given a case ending, and asks for the number with a period. Polish law designates an article
 * or a passage inserted after an existing one by its number and one letter, as in {@code Art. 32a.}
 * or {@code 1a.}, and the period already closes the designation. The suggested {@code 32.} would name
 * a different article. A number with a case ending, as in {@code w 3-cim rozdziale}, and a designation
 * written without its closing period stay reported.
 */
@UtilityClass
final class InsertedDesignation {

    private static final String RULE = "LICZEBNIKI";

    private static final Pattern DESIGNATION = Pattern.compile("\\d+[a-z]");

    private static final String PERIOD = ".";

    /**
     * Keeps a match unless it marks a designation followed directly by a period.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !designated(match);
    }

    private static boolean designated(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        return marked.size() == 1 && DESIGNATION.matcher(marked.getFirst().getToken()).matches()
            && MarkedTokens.after(match, marked.getFirst()).stream().findFirst()
                .filter(next -> PERIOD.equals(next.getToken()) && !next.isWhitespaceBefore())
                .isPresent();
    }
}
