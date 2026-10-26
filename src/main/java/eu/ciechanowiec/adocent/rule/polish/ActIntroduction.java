package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;

/**
 * A full title followed by an attempted abbreviation introduction.
 *
 * @param start  the full title's first source position
 * @param end    the attempted introduction's last exclusive position
 * @param words  the author's title with issuer, date and act number removed
 * @param direct whether the author used direct parentheses
 */
record ActIntroduction(int start, int end, String words, boolean direct) {

    boolean matches(ActToken token) {
        return AcronymExpansions.matches(this.words(), token.canonical().replace(".", ""));
    }
}
