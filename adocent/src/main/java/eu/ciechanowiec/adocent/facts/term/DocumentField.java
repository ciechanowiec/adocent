package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the document field group.
 */
public enum DocumentField implements SourceFieldName {

    /**
     * {@code Parties}.
     */
    PARTIES("source.field.parties"),

    /**
     * {@code Concluded on}.
     */
    CONCLUDED_ON("source.field.concludedOn"),

    /**
     * {@code Governing law}.
     */
    GOVERNING_LAW("source.field.governingLaw"),

    /**
     * {@code Issuing body}.
     */
    ISSUING_BODY("source.field.issuingBody"),

    /**
     * {@code Register}.
     */
    REGISTER("source.field.register"),

    /**
     * {@code Entry number}.
     */
    ENTRY_NUMBER("source.field.entryNumber"),

    /**
     * {@code Issuer}.
     */
    ISSUER("source.field.issuer"),

    /**
     * {@code Kind}.
     */
    KIND("source.field.kind"),

    /**
     * The source's number.
     */
    NUMBER("source.field.number"),

    /**
     * {@code Amount}.
     */
    AMOUNT("source.field.amount"),

    /**
     * {@code Period covered}.
     */
    PERIOD_COVERED("source.field.periodCovered");

    private final String id;

    DocumentField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
