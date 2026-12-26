package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;

/**
 * One complete or recognizably incomplete court number in its original source coordinates.
 *
 * @param repertory the catalog family that recognizes the number
 * @param match     the original match, including named grammatical parts
 * @param spellings the distinct official forms supported by the matching families
 */
public record CaseSignature(CourtRepertory repertory, MatchResult match, List<String> spellings) {

    /**
     * Preserves the immutable set of possible native spellings.
     */
    public CaseSignature {
        spellings = List.copyOf(spellings);
    }

    CaseSignature(CourtRepertory repertory, MatchResult match) {
        this(repertory, match, List.of(repertory.canonical(match)));
    }

    /**
     * Gives official capitalization only when the text identifies one unambiguous form.
     *
     * @return the corrected signature, absent when a numeral is malformed or issuer evidence is needed
     */
    public Optional<String> canonical() {
        return this.validNumerals() && this.spellings().size() == 1
            ? Optional.of(this.spellings().getFirst()) : Optional.empty();
    }

    /**
     * Says whether the signature carries its two-digit year.
     *
     * @return whether the year is present
     */
    public boolean dated() {
        return this.match().start("year") >= 0;
    }

    /**
     * Validates captured division and sequence numerals without guessing a replacement value.
     *
     * @return whether every present Roman component is canonical apart from letter case
     */
    public boolean validNumerals() {
        return this.match().namedGroups().keySet().stream()
            .filter(key -> "division".equals(key) || "sequence".equals(key))
            .flatMap(key -> Optional.ofNullable(this.match().group(key)).stream())
            .allMatch(value -> new RomanNumeral(value).valid());
    }

    /**
     * Tests complete containment without hiding neighboring words or quantities.
     *
     * @param start the candidate start
     * @param end   the candidate end
     * @return whether both ends lie within the signature
     */
    public boolean holds(int start, int end) {
        return this.match().start() <= start && end <= this.match().end();
    }
}
