package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A full Polish date after od, read as a range of two numbers.
 *
 * <p>LanguageTool's {@code OD_X_Y_OD_X_DO_Y} objects to a range opened by {@code od} and closed by
 * something other than {@code do}, as in {@code od 2-3 lat}, and suggests {@code od 2 do 3}. It also
 * takes the period inside a date for the mark between two numbers, so {@code Od 15.05.2025 r.} receives
 * the suggestion {@code Od 15 do 05}. A date written as day, month and four-digit year with periods
 * after {@code od} names one day, so the match keeps no finding. A range such as {@code od 12-17
 * lutego} or {@code od 2-3 dni po wystąpieniu wysypki} stays reported.
 */
@UtilityClass
final class DatedRange {

    private static final String RULE = "OD_X_Y_OD_X_DO_Y";

    private static final String FROM = "od";

    private static final Pattern DATE = Pattern.compile("\\d{1,2}\\.\\d{1,2}\\.\\d{4}(?!\\d)");

    /*
     * A date is read as at most five tokens: day, period, month, period and year.
     */
    private static final int DATE_TOKENS = 5;

    /**
     * Keeps a match unless od opens a full date.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !dated(match);
    }

    private static boolean dated(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        return !marked.isEmpty() && FROM.equalsIgnoreCase(marked.getFirst().getToken())
            && DATE.matcher(written(MarkedTokens.after(match, marked.getFirst()))).lookingAt();
    }

    /*
     * The tokens after from are joined up to the first space, so a date written without spaces reads
     * as one piece.
     */
    private static String written(List<AnalyzedTokenReadings> after) {
        StringBuilder written = new StringBuilder();
        for (AnalyzedTokenReadings token : after.subList(0, Math.min(DATE_TOKENS, after.size()))) {
            if (!written.isEmpty() && token.isWhitespaceBefore()) {
                break;
            }
            written.append(token.getToken());
        }
        return written.toString();
    }
}
