package eu.ciechanowiec.adocent.notation;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A catalog spelling that a legal reference replaces in a stated context.
 *
 * @param form      the spelling being replaced
 * @param canonical the preferred spelling or explicit repair instruction
 * @param context   the context in which the replacement applies
 */
public record RejectedUnitForm(String form, String canonical, String context) {

    private static final String FULL_WORD = "full-word";

    /**
     * Keeps a multiword catalog form recognizable across Unicode spaces and wrapped source lines.
     *
     * @return the quoted form with whitespace boundaries
     */
    public String pattern() {
        return Pattern.quote(this.form()).replace(" ", "\\E\\s+\\Q");
    }

    /**
     * Recognizes the form as a unit label, a full word with either initial case and nothing glued to it.
     *
     * @return the label pattern of this form
     */
    public String labelPattern() {
        if (!this.fullWord()) {
            return Pattern.quote(this.form());
        }
        String initial = this.form().substring(0, 1);
        return "(?:[" + initial.toUpperCase(Locale.ROOT) + initial.toLowerCase(Locale.ROOT) + "]"
            + Pattern.quote(this.form().substring(1)) + "(?!\\p{L}))";
    }

    /**
     * Says whether an author's label is this form, ignoring the initial case of a full word.
     *
     * @param label the label as written
     * @return whether the label is this rejected form
     */
    public boolean writes(String label) {
        return this.fullWord() ? this.form().equalsIgnoreCase(label) : this.form().equals(label);
    }

    /**
     * Says whether the form is a full word written in place of the abbreviated label.
     *
     * @return whether the catalog declares the form a full word
     */
    public boolean fullWord() {
        return FULL_WORD.equals(this.context());
    }
}
