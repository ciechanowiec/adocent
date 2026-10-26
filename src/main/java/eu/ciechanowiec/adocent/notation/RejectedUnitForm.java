package eu.ciechanowiec.adocent.notation;

import java.util.regex.Pattern;

/**
 * A catalog spelling that a legal reference replaces in a stated context.
 *
 * @param form      the spelling being replaced
 * @param canonical the preferred spelling or explicit repair instruction
 * @param context   the context in which the replacement applies
 */
public record RejectedUnitForm(String form, String canonical, String context) {

    /**
     * Keeps a multiword catalog form recognizable across Unicode spaces and wrapped source lines.
     *
     * @return the quoted form with whitespace boundaries
     */
    public String pattern() {
        return Pattern.quote(this.form()).replace(" ", "\\E\\s+\\Q");
    }
}
