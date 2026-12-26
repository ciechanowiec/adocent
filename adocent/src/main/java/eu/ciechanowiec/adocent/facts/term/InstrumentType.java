package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the instrument type group.
 */
public enum InstrumentType implements SourceType {

    /**
     * {@code Contract}.
     */
    CONTRACT("source.type.contract"),

    /**
     * {@code Legal source}.
     */
    LEGAL_SOURCE("source.type.legalSource"),

    /**
     * {@code Filing}.
     */
    FILING("source.type.filing"),

    /**
     * {@code Official record}.
     */
    OFFICIAL_RECORD("source.type.officialRecord"),

    /**
     * {@code Financial record}.
     */
    FINANCIAL_RECORD("source.type.financialRecord"),

    /**
     * {@code Standard}.
     */
    STANDARD("source.type.standard");

    private final String id;

    InstrumentType(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
