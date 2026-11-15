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

    private static final Pattern STRAY_PERIOD = Pattern.compile("(?U)\\.\\s+\\p{Ll}");

    /**
     * Gives the individual designations, preserving their original spelling.
     *
     * @return the ordered designations of this unit's list or range
     */
    public List<String> designations() {
        return CONTINUATION.splitAsStream(this.match().group("designation")).toList();
    }

    /**
     * Gives the preferred spelling without choosing a different identifier. A label written as a full
     * word keeps the form the author gave it.
     *
     * @return the canonical label and designation list
     */
    public String canonical() {
        String label = this.unit().inflected() ? this.match().group("label") : this.unit().keyword();
        return label + " " + LegalDesignation.canonical(this.match().group("designation"));
    }

    /**
     * Checks the normalized identifiers against this unit's declared grammar.
     *
     * @return whether each identifier has the shape required by this unit
     */
    public boolean validDesignations() {
        return this.designations().stream().map(LegalDesignation::canonical).allMatch(this.unit()::accepts);
    }

    /**
     * Says whether only a period separates this unit from a narrower one, as in {@code art. 50a. ust. 1}.
     * A lowercase label cannot open a sentence, so the period interrupts one reference.
     *
     * @param text  the wording both units were read from
     * @param after the unit that follows this one
     * @return whether a stray period joins the two units
     */
    public boolean strayPeriodBefore(String text, LegalUnitSpan after) {
        return this.unit().order() < after.unit().order() && STRAY_PERIOD.matcher(text)
            .region(this.match().end(), after.match().start() + 1).matches();
    }
}
