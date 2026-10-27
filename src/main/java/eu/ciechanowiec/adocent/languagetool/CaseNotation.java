package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.notation.CaseSignatures;
import java.util.Set;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * Known court identifiers retain native spelling and case in both document languages.
 *
 * @param written the sentence before language-engine projection
 */
record CaseNotation(String written) {

    private static final Set<String> CASE_RULES = Set.of(
        "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER", "UPPERCASE_SENTENCE_START", "SENTENCE_WHITESPACE"
    );

    boolean keeps(RuleMatch match) {
        boolean spelling = match.getRule() instanceof SpellingCheckRule;
        return !(spelling || CASE_RULES.contains(match.getRule().getId()))
            || new CaseSignatures(this.written()).outside(match.getFromPos(), match.getToPos());
    }
}
