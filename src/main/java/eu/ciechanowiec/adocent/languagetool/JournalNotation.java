package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.notation.JournalReferences;
import org.languagetool.rules.RuleMatch;

/**
 * A recognized journal address keeps its catalog abbreviations in both document languages.
 *
 * <p>An issuer abbreviation such as {@code Pom.} in {@code Dz. Urz. Woj. Pom. z 2018 r. poz. 102} is not a
 * dictionary word, and the engine ends a sentence at its period. A match that begins inside a recognized
 * address is therefore left out, whatever the rule. The Polish promulgation rule judges the address.
 *
 * @param written the sentence before language-engine projection
 */
record JournalNotation(String written) {

    boolean keeps(RuleMatch match) {
        return !new JournalReferences(this.written()).contains(match.getFromPos(), match.getFromPos() + 1);
    }
}
