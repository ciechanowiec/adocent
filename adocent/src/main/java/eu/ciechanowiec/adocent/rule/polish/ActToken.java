package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import java.util.Optional;

/**
 * One author's act abbreviation at its original positions.
 *
 * @param written the original spelling
 * @param start   the inclusive start within the prose owner
 * @param end     the exclusive end
 */
record ActToken(String written, int start, int end) {

    String canonical() {
        return ActAbbreviationCandidate.canonical(this.written());
    }

    Optional<EstablishedAct> established() {
        return EstablishedAct.spelling(this.written());
    }
}
