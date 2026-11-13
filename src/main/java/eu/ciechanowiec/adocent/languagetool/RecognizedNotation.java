package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.notation.LegalIdentifiers;
import org.languagetool.rules.RuleMatch;

/**
 * Recognized identifiers keep their notation in both document languages.
 *
 * <p>A repertory symbol such as {@code P} in {@code P 14/10}, an issuer abbreviation such as {@code Pom.}
 * in {@code Dz. Urz. Woj. Pom. z 2018 r. poz. 102}, the letters {@code WE} in {@code 95/46/WE} and the
 * numbers of a file mark such as {@code DKN.5131.17.2024} are no words. The engine reads them as an
 * abbreviation missing its period, a sentence end, the preposition {@code we} or an impossible date. A
 * match that begins inside a recognized identifier, as {@link LegalIdentifiers} describes, is therefore
 * left out, whatever the rule. The Polish rules judge the notation of signatures and journal addresses.
 *
 * @param written the sentence before language-engine projection
 */
record RecognizedNotation(String written) {

    boolean keeps(RuleMatch match) {
        int from = match.getFromPos();
        return !new LegalIdentifiers(this.written()).holds(from, from + 1);
    }
}
