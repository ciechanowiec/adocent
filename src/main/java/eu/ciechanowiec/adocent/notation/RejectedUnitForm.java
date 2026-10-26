package eu.ciechanowiec.adocent.notation;

/**
 * A catalog spelling that a legal reference replaces in a stated context.
 *
 * @param form      the spelling being replaced
 * @param canonical the preferred spelling or explicit repair instruction
 * @param context   the context in which the replacement applies
 */
public record RejectedUnitForm(String form, String canonical, String context) {
}
