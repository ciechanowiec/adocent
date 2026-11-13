package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.notation.CaseSignatures;
import org.languagetool.rules.RuleMatch;

/**
 * Known court identifiers retain native spelling and case in both document languages.
 *
 * <p>A repertory symbol is not a word. A match that begins inside a recognized signature reads a
 * symbol such as {@code P} in {@code P 14/10} or {@code W} in {@code W 10/93} as an abbreviation
 * missing its period or as a preposition, so it is left out, whatever the rule.
 *
 * @param written the sentence before language-engine projection
 */
record CaseNotation(String written) {

    boolean keeps(RuleMatch match) {
        return new CaseSignatures(this.written()).outside(match.getFromPos(), match.getFromPos() + 1);
    }
}
