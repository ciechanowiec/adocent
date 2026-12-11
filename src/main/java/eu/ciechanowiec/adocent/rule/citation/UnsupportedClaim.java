package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.rule.citation.signal.SignalMatch;
import java.util.List;

/**
 * One claim and the signals it states that none of its own quotes states.
 *
 * @param segment the claim segment and its attached citation footnotes
 * @param missing the signals of the claim that no attached quote carries
 */
record UnsupportedClaim(ClaimSegment segment, List<SignalMatch> missing) {

    /**
     * Copies the signals so that the claim cannot be changed through the list it was made with.
     */
    UnsupportedClaim {
        missing = List.copyOf(missing);
    }

    /**
     * Gives the signals in the order they are written.
     *
     * @return the signals, copied so that the claim cannot be changed through the list it was made
     *         with
     */
    @Override
    public List<SignalMatch> missing() {
        return List.copyOf(this.missing);
    }
}
