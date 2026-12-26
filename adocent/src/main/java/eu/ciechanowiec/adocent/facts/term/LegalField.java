package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities for legal source fields.
 */
public enum LegalField implements SourceFieldName {

    /**
     * The legal effect of an act.
     */
    CHARACTER("source.field.character"),

    /**
     * The official journal address.
     */
    PROMULGATION("source.field.promulgation"),

    /**
     * The European Legislation Identifier.
     */
    ELI("source.field.eli"),

    /**
     * The date of the represented state of the law.
     */
    LAW_AS_OF("source.field.lawAsOf"),

    /**
     * The amendments after the consolidated text.
     */
    LATER_AMENDMENTS("source.field.laterAmendments"),

    /**
     * The court signature or administrative case reference.
     */
    SIGNATURE("source.field.signature"),

    /**
     * The finality of an individual determination.
     */
    FINALITY("source.field.finality"),

    /**
     * The deciding bench.
     */
    BENCH("source.field.bench"),

    /**
     * The European Case Law Identifier.
     */
    ECLI("source.field.ecli"),

    /**
     * The CELEX document identifier.
     */
    CELEX("source.field.celex"),

    /**
     * The name of an EU case.
     */
    CASE_NAME("source.field.caseName"),

    /**
     * The parliamentary term.
     */
    TERM("source.field.term"),

    /**
     * The parliamentary print number.
     */
    PRINT_NUMBER("source.field.printNumber");

    private final String id;

    LegalField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
