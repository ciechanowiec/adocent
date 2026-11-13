package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import java.util.Optional;
import java.util.regex.MatchResult;

/**
 * A full title followed by an attempted abbreviation introduction.
 *
 * @param start    the full title's first source position
 * @param end      the attempted introduction's last exclusive position
 * @param words    the author's title with issuer, date and act number removed
 * @param direct   whether the author used direct parentheses
 * @param title    the author's full title as written
 * @param undashed the proper title head written after the date without the separating {@code " - "}
 */
record ActIntroduction(
    int start, int end, String words, boolean direct, String title, Optional<MatchResult> undashed
) {

    /**
     * Accepts letters that spell the title, or the established name of the act the title identifies.
     *
     * @param token the introduced abbreviation
     * @return whether the introduction establishes the abbreviation
     */
    boolean matches(ActToken token) {
        boolean spelled = AcronymExpansions.matches(this.words(), token.canonical().replace(".", ""));
        return spelled || token.established().filter(EstablishedAct::introduced)
            .filter(act -> act.identifiedBy(this.title())).isPresent();
    }
}
