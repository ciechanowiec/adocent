package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * A statutory company abbreviation and the closed spelling variants that the manual rejects.
 *
 * @param abbreviation the spelling permitted by the statute
 * @param form         the full company form
 * @param basis        the statutory provision
 * @param rejected     the noncanonical spellings
 */
public record CompanyForm(String abbreviation, String form, String basis, List<String> rejected) {

    /**
     * Preserves the catalog as an immutable value.
     */
    public CompanyForm {
        rejected = List.copyOf(rejected);
    }

    /**
     * Finds independently bounded rejected spellings, accepting ordinary and nonbreaking whitespace.
     *
     * @param text the author's wording
     * @return the spelling occurrences
     */
    public List<MatchResult> rejectedIn(String text) {
        return Pattern.compile(
            "(?U)(?<![\\p{L}\\p{N}_.])" + PolishLegalNotation.alternatives(this.rejected())
                .replace(" ", "\\E\\s+\\Q") + "(?![\\p{L}\\p{N}_]|\\.\\p{L})"
        ).matcher(text).results().toList();
    }

    /**
     * Identifies letter-only forms that also occur as unrelated acronyms or act abbreviations.
     *
     * @return whether a company context is required for a spelling correction
     */
    public boolean ambiguous() {
        return this.abbreviation().matches("(?:\\p{Lu}\\.)+");
    }
}
