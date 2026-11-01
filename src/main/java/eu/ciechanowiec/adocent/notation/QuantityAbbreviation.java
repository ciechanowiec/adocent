package eu.ciechanowiec.adocent.notation;

import java.util.regex.Pattern;

/**
 * An ordinary dotted abbreviation that completes a written height, year or age instead of naming an act.
 *
 * @param abbreviation the canonical lowercase spelling
 * @param quantity     the pattern of the value written directly before the abbreviation
 */
public record QuantityAbbreviation(String abbreviation, String quantity) {

    /**
     * Checks whether the catalog value stands directly before an abbreviation with these letters.
     *
     * @param text    the wording being inspected
     * @param written the abbreviation as the author wrote it
     * @param start   the abbreviation's first position within the wording
     * @return whether the abbreviation completes its declared quantity
     */
    public boolean completes(String text, String written, int start) {
        return this.abbreviation().equals(ActAbbreviationCandidate.canonical(written)) && Pattern.compile(
            "(?U)(?<![\\p{L}\\p{N}_])(?:" + this.quantity() + ")\\s+$"
        ).matcher(text.substring(0, start)).find();
    }
}
