package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the record type group.
 */
public enum RecordType implements SourceType {

    /**
     * {@code Correspondence}.
     */
    CORRESPONDENCE("source.type.correspondence"),

    /**
     * {@code Email}.
     */
    EMAIL("source.type.email"),

    /**
     * {@code Minutes}.
     */
    MINUTES("source.type.minutes"),

    /**
     * {@code Ticket}.
     */
    TICKET("source.type.ticket"),

    /**
     * {@code Repository}.
     */
    REPOSITORY("source.type.repository");

    private final String id;

    RecordType(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
