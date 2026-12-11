package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the Polish rules raise about statutory references and case signatures.
 */
public enum PolishReferenceMessage implements FindingWording {

    /**
     * A case signature written in monospace.
     */
    SIGNATURE_MONOSPACE("message.polish.caseCitation.monospace"),

    /**
     * A case signature written outside its official form.
     */
    SIGNATURE_OFFICIAL("message.polish.caseCitation.official"),

    /**
     * A case signature outside its parentheses after the date.
     */
    SIGNATURE_PLACEMENT("message.polish.caseCitation.placement"),

    /**
     * A case signature with a malformed Roman numeral.
     */
    SIGNATURE_ROMAN_NUMERAL("message.polish.caseCitation.romanNumeral"),

    /**
     * A case signature without its two-digit year.
     */
    SIGNATURE_YEAR("message.polish.caseCitation.year"),

    /**
     * A case signature that several repertories could spell.
     */
    SIGNATURE_AMBIGUOUS("message.polish.caseCitation.ambiguous"),

    /**
     * A recorded European Union case name written without italics.
     */
    EU_CASE_NAME("message.polish.caseCitation.euCaseName"),

    /**
     * A statutory unit with a malformed designation.
     */
    UNIT_DESIGNATION("message.polish.legalUnitReference.designation"),

    /**
     * Statutory units written outside their order.
     */
    UNIT_ORDER("message.polish.legalUnitReference.order"),

    /**
     * A list that a narrower unit swallows, missing its broader label.
     */
    UNIT_REPEAT("message.polish.legalUnitReference.repeatUnit"),

    /**
     * A stray period after a designation.
     */
    UNIT_PERIOD("message.polish.legalUnitReference.period"),

    /**
     * A reference that names no act.
     */
    BARE_REFERENCE("message.polish.legalUnitReference.bareReference"),

    /**
     * A reference naming an act with an established name by its title.
     */
    ESTABLISHED_FOR_TITLE("message.polish.legalUnitReference.establishedForTitle"),

    /**
     * A reference naming an act with an established name by a link to a definition.
     */
    ESTABLISHED_FOR_DEFINITION("message.polish.legalUnitReference.establishedForDefinition"),

    /**
     * A reference naming its act by its title.
     */
    ABBREVIATION_FOR_TITLE("message.polish.legalUnitReference.abbreviationForTitle"),

    /**
     * A reference naming its act by a link to a definition.
     */
    ABBREVIATION_FOR_DEFINITION("message.polish.legalUnitReference.abbreviationForDefinition");

    private final String id;

    PolishReferenceMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
