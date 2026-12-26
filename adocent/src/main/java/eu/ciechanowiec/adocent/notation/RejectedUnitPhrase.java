package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import java.util.regex.Pattern;

/**
 * A catalog phrase that a legal reference replaces, with the instruction that names the repair.
 *
 * @param form   the phrase being replaced
 * @param reason the wording-catalog identity of the repair instruction
 */
public record RejectedUnitPhrase(String form, LegalProseWording reason) {

    /**
     * Keeps a multiword phrase recognizable across Unicode spaces and wrapped source lines.
     *
     * @return the quoted phrase with whitespace boundaries
     */
    public String pattern() {
        return Pattern.quote(this.form()).replace(" ", "\\E\\s+\\Q");
    }
}
