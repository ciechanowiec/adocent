package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A verb that shares its spelling with a plural noun, read as the antecedent of a relative clause.
 *
 * <p>LanguageTool's {@code RELATIVE_CLAUSE_AGREEMENT} asks for {@code are} in {@code The treaty names
 * who is liable}, because it reads {@code names} as a plural noun that {@code who} refers to. A singular
 * noun directly before a word that can also be the verb {@code VBZ} makes that word the verb of the
 * singular subject, and the relative clause then names its object. Every other antecedent stays
 * reported, including {@code The names who is responsible} and {@code Big names who is famous}.
 */
@UtilityClass
final class SingularSubjectVerb {

    private static final String RULE = "RELATIVE_CLAUSE_AGREEMENT";

    private static final String SINGULAR = "NN";

    private static final List<String> PLURAL = List.of("NNS", "NNPS");

    private static final String VERB = "VBZ";

    private static final List<String> RELATIVE = List.of("WP", "WDT");

    /**
     * Keeps a match unless its apparent antecedent is the verb of a singular subject.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !verbOfSingularSubject(match);
    }

    private static boolean verbOfSingularSubject(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        if (marked.isEmpty()) {
            return false;
        }
        List<AnalyzedTokenReadings> before = MarkedTokens.before(match, marked.getFirst());
        return before.size() >= 3 && relativeClause(before);
    }

    /*
     * The three tokens before the match are a singular noun, a verb, and a relative pronoun.
     */
    private static boolean relativeClause(List<AnalyzedTokenReadings> before) {
        int size = before.size();
        return relative(before.get(size - 1)) && before.get(size - 2).hasPosTag(VERB)
            && singularNoun(before.get(size - 3));
    }

    private static boolean relative(AnalyzedTokenReadings token) {
        return RELATIVE.stream().anyMatch(token::hasPosTag);
    }

    private static boolean singularNoun(AnalyzedTokenReadings token) {
        return token.hasPosTagStartingWith(SINGULAR) && PLURAL.stream().noneMatch(token::hasPosTag);
    }
}
