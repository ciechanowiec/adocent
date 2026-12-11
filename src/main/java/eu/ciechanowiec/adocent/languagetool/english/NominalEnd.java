package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The noun phrase {@code the low end} or {@code the high end} as the subject of a verb.
 *
 * <p>LanguageTool's {@code HIGH_END_HYPHEN} asks for the hyphenated adjective whenever the two words
 * stand together. The hyphen belongs only to the adjective before a noun, as in {@code a low-end
 * product}. When a finite verb follows {@code end}, the phrase is a noun phrase and the subject of
 * that verb, as in {@code The low end holds one product}, and takes no hyphen. A word that can be
 * either a verb or a plural noun is the noun the adjective modifies when another finite verb follows
 * it, as in {@code The low end services grow}, so that wording stays reported.
 */
@UtilityClass
final class NominalEnd {

    private static final String RULE = "HIGH_END_HYPHEN";

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    /**
     * Keeps a match unless a verb follows the marked phrase.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !subject(match);
    }

    private static boolean subject(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        if (marked.isEmpty()) {
            return false;
        }
        List<AnalyzedTokenReadings> after = MarkedTokens.after(match, marked.getLast());
        return !after.isEmpty() && finite(after.getFirst()) && alone(after);
    }

    /*
     * The finite verb after the match is the last token, or the token after it is no finite verb.
     */
    private static boolean alone(List<AnalyzedTokenReadings> after) {
        return after.size() == 1 || !finite(after.get(1));
    }

    private static boolean finite(AnalyzedTokenReadings token) {
        return FINITE.stream().anyMatch(token::hasPosTagStartingWith);
    }
}
