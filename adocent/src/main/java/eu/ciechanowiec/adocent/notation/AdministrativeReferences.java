package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.MatchResult;

/**
 * An authority's file marks, read by the catalog grammar.
 *
 * <p>A file mark such as {@code DKN.5131.17.2024} identifies a case of an office. Its letters are no
 * acronym, and its numbers are neither a date nor a count, so the checks that would read them that way
 * leave a recognized mark alone.
 *
 * @param text the original wording
 */
public record AdministrativeReferences(CharSequence text) {

    /**
     * Reads every complete file mark.
     *
     * @return the marks at their original offsets
     */
    public List<MatchResult> matches() {
        return LegalSourceCatalog.administrativeReference().matcher(this.text()).results().toList();
    }
}
