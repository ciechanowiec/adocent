package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The Polish medical term for an incubation period, read as a reflexive verb missing its pronoun.
 *
 * <p>LanguageTool's {@code ZWROTNE_BEZ_SIE} objects to a verb that Polish uses only with {@code się}
 * when the pronoun is missing, and it reads the noun {@code wylęgania} as a form of {@code wylęgać się}.
 * The established term {@code okres wylęgania} names the period, as in {@code Okres wylęgania wynosi
 * 7-14 dni} or {@code dzięki długiemu okresowi wylęgania}, so {@code wylęgania} after any case form of
 * {@code okres} keeps no finding. Every other word stays reported, including {@code Wirus wylęga w
 * organizmie}.
 */
@UtilityClass
final class IncubationPeriod {

    private static final String RULE = "ZWROTNE_BEZ_SIE";

    private static final String INCUBATION = "wylęgania";

    private static final Set<String> PERIOD = Set.of(
        "okres", "okresu", "okresowi", "okresem", "okresie", "okresy", "okresów", "okresom", "okresami", "okresach"
    );

    /**
     * Keeps a match unless it marks wylęgania right after a form of okres.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !named(match);
    }

    private static boolean named(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        if (!List.of(INCUBATION).equals(marked.stream().map(IncubationPeriod::lower).toList())) {
            return false;
        }
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, marked.getFirst());
        return !before.isEmpty() && PERIOD.contains(lower(before.getLast()));
    }

    private static String lower(AnalyzedTokenReadings token) {
        return token.getToken().toLowerCase(Locale.ROOT);
    }
}
