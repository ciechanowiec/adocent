package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The computing noun {@code callable} read only as an adjective by the English dictionary.
 *
 * <p>A callable names a construct that can be invoked, so the marked phrases {@code a callable}
 * and {@code an callable} already contain their noun. The latter still needs its article corrected
 * by the independent article rule. Only the missing-noun rule is answered here, and only for those
 * complete marked phrases. Other adjectives in the same sentence remain checked.
 */
@UtilityClass
final class CallableNoun {

    private static final String RULE = "DT_JJ_NO_NOUN";

    private static final Set<String> PHRASES = Set.of("a callable", "an callable");

    /**
     * Keeps a match unless the missing-noun rule marked an article and the noun callable alone.
     *
     * @param match the original match, before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !PHRASES.contains(phrase(match));
    }

    private static String phrase(RuleMatch match) {
        return MarkedTokens.of(match).stream()
            .map(AnalyzedTokenReadings::getToken)
            .collect(Collectors.joining(" "))
            .toLowerCase(Locale.ROOT);
    }
}
