package eu.ciechanowiec.adocent.notation;

import java.util.regex.MatchResult;

/**
 * A complete recognized journal address and its catalogued publication grammar.
 *
 * @param journal the shared definition that recognizes the address
 * @param match   the address's unchanged source coordinates
 */
public record JournalReference(LegalJournal journal, MatchResult match) {

    /**
     * Checks authored notation while allowing wrapping and typographic spaces between words.
     *
     * @return whether the address retains a canonical form and valid calendar date
     */
    public boolean canonical() {
        return this.journal().accepts(this.match().group().replaceAll("(?U)\\s+", " "));
    }
}
