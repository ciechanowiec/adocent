package eu.ciechanowiec.adocent.notation;

import java.util.Optional;
import java.util.regex.MatchResult;

/**
 * A complete recognized journal address and its catalogued publication grammar.
 *
 * @param journal the shared definition that recognizes the address
 * @param match   the address's unchanged source coordinates
 */
public record JournalReference(LegalJournal journal, MatchResult match) {

    /*
     * The first year whose journals carry positions without issue numbers.
     */
    private static final int FIRST_UNNUMBERED_YEAR = 2012;

    /**
     * Checks authored notation while allowing wrapping and typographic spaces between words.
     *
     * @return whether the address retains a canonical form and valid calendar date
     */
    public boolean canonical() {
        return this.journal().accepts(this.match().group().replaceAll("(?U)\\s+", " "));
    }

    /**
     * Says whether the address writes an issue number for a year whose journal has none.
     *
     * @return whether a numbered journal's address carries an issue from 2012 or later
     */
    public boolean unnumberedIssue() {
        return this.journal().numbered() && Optional.ofNullable(this.match().group("issue")).isPresent()
            && Integer.parseInt(this.match().group("year")) >= FIRST_UNNUMBERED_YEAR;
    }
}
