package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Two question phrases with an infinitive each, separated by a comma in a series.
 *
 * <p>LanguageTool's {@code NO_COMMA_BEFORE_INDIRECT_QUESTION} reads {@code know}, {@code ask} or
 * {@code wonder} before a comma and a question word as a verb introducing an indirect question, as in
 * {@code Do you know, what to do?}, where the comma does not belong. When that verb is the infinitive
 * after {@code what}, {@code which}, {@code who} or {@code whom}, as in {@code what to know, what to
 * do}, the question word before it is already its object, so it introduces no question. The phrase
 * after the comma, a question word with its own {@code to}, is then a second member of a series, and
 * the comma separates the two. A verb with no object question word and {@code to} before it, as in
 * {@code I want to know, what to do} or {@code how to know, which form applies}, and a question after
 * the comma that has no infinitive stay reported.
 */
@UtilityClass
final class ParallelQuestion {

    private static final String RULE = "NO_COMMA_BEFORE_INDIRECT_QUESTION";

    private static final String TO = "to";

    private static final Pattern OBJECT_WORD = Pattern.compile("wh(?:at|ich|o|om)");

    /**
     * Keeps a match unless the comma separates two question phrases with an infinitive each.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !parallel(match);
    }

    private static boolean parallel(RuleMatch match) {
        List<AnalyzedTokenReadings> pattern = PatternTokens.of(match);
        if (pattern.isEmpty()) {
            return false;
        }
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, pattern.getFirst()).reversed();
        boolean infinitive = before.size() > 1 && TO.equals(lower(before.getFirst()));
        boolean answered = infinitive && OBJECT_WORD.matcher(lower(before.get(1))).matches();
        return answered && TO.equals(lower(pattern.getLast()));
    }

    private static String lower(AnalyzedTokenReadings token) {
        return token.getToken().toLowerCase(Locale.ROOT);
    }
}
