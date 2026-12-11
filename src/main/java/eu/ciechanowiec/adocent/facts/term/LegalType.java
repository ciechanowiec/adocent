package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities for legal source types.
 */
public enum LegalType implements SourceType {

    /**
     * An act of the Polish legal order.
     */
    POLISH_ACT("source.type.polishAct"),

    /**
     * A Polish ruling or individual determination.
     */
    POLISH_RULING("source.type.polishRuling"),

    /**
     * A nonbinding Polish authority position.
     */
    POLISH_POSITION("source.type.polishPosition"),

    /**
     * A Polish legislative document.
     */
    POLISH_LEGISLATIVE_MATERIAL("source.type.polishLegislativeMaterial"),

    /**
     * An act of the European Union legal order.
     */
    EU_ACT("source.type.euAct"),

    /**
     * A European Union court ruling.
     */
    EU_RULING("source.type.euRuling");

    private final String id;

    LegalType(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
