package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.Locale;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A Polish gdy introduced by an expression that a comma already sets off, read as punctuated.
 *
 * <p>LanguageTool's {@code BRAK_PRZECINKA_GDY} asks for a comma before {@code gdy}. When an expression
 * such as {@code na przykład} or {@code zwłaszcza} joins {@code gdy}, the comma stands before the whole
 * combination, as in {@code ułatwia przeglądanie tekstu, na przykład gdy akapit jest długi}, which is
 * the punctuation the rule's own exceptions accept for {@code przynajmniej gdy} and {@code dopiero gdy}.
 * Without that comma, or with the expression opening the sentence, the finding stays.
 */
@UtilityClass
final class IntroducedConjunction {

    private static final String RULE = "BRAK_PRZECINKA_GDY";

    private static final String COMMA = ",";

    private static final List<List<String>> EXPRESSIONS = List.of(
        List.of("na", "przykład"), List.of("np."), List.of("np", "."), List.of("zwłaszcza"), List.of("szczególnie"),
        List.of("również")
    );

    /**
     * Keeps a match unless a comma already stands before the expression introducing its conjunction.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !introduced(match);
    }

    private static boolean introduced(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        List<String> before = marked.isEmpty() ? List.of()
            : MarkedTokens.before(match, marked.getLast()).stream()
                .map(token -> token.getToken().toLowerCase(Locale.ROOT))
                .toList();
        return EXPRESSIONS.stream().anyMatch(expression -> commaFirst(before, expression));
    }

    private static boolean commaFirst(List<String> before, List<String> expression) {
        int start = before.size() - expression.size();
        return start > 0 && before.subList(start, before.size()).equals(expression)
            && COMMA.equals(before.get(start - 1));
    }
}
