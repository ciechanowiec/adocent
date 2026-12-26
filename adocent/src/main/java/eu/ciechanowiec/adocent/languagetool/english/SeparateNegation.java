package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A negation and a negative pronoun belonging to different clauses.
 *
 * <p>LanguageTool's third {@code DOUBLE_NEGATIVE} pattern reads a negation, the verb after it, one
 * optional token, and {@code nothing}, {@code nobody} or {@code nowhere}. When that optional token is a
 * finite verb, the negation closes its own clause before it and the pronoun is the object of the
 * second verb, as in {@code A module whose login phase didn't succeed contributes nothing}. The
 * sentence states a single negative.
 *
 * <p>A token that is no finite verb, as the pronoun in {@code Nobody told me nothing}, keeps the
 * finding, and so does a pronoun right after the negated verb.
 */
@UtilityClass
final class SeparateNegation {

    private static final String PATTERN = "DOUBLE_NEGATIVE[3]";

    private static final int SEPARATED = 4;

    private static final int SECOND_VERB = 2;

    private static final List<String> FINITE = List.of("VBZ", "VBD", "VBP");

    /**
     * Keeps a match unless a finite verb stands between the negated verb and the negative pronoun.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !separated(PatternTokens.of(match));
    }

    private static boolean separated(List<AnalyzedTokenReadings> tokens) {
        return tokens.size() == SEPARATED && FINITE.stream().anyMatch(tokens.get(SECOND_VERB)::hasPosTag);
    }
}
