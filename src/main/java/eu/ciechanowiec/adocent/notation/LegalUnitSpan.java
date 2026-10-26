package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One unit reference retaining exact source offsets for both its label and designation list.
 *
 * @param unit  the catalog definition
 * @param match the original source match with label and designation groups
 */
public record LegalUnitSpan(LegalUnit unit, MatchResult match) {

    private static final Pattern CONTINUATION = Pattern.compile(
        LegalDesignation.CONTINUATION, Pattern.UNICODE_CHARACTER_CLASS
    );

    /**
     * Gives the individual designations, preserving their original spelling.
     *
     * @return the ordered designations of this unit's list or range
     */
    public List<String> designations() {
        return CONTINUATION.splitAsStream(this.match().group("designation")).toList();
    }

    /**
     * Gives the preferred spelling without choosing a different identifier.
     *
     * @return the canonical label and designation list
     */
    public String canonical() {
        return this.unit().keyword() + " " + LegalDesignation.canonical(this.match().group("designation"));
    }

    /**
     * Checks the normalized identifiers against this unit's declared grammar.
     *
     * @return whether each identifier has the shape required by this unit
     */
    public boolean validDesignations() {
        return this.designations().stream().map(LegalDesignation::canonical).allMatch(this.unit()::accepts);
    }
}
