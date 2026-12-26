package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the technical field group.
 */
public enum TechnicalField implements SourceFieldName {

    /**
     * The system described by the source.
     */
    SYSTEM("source.field.system"),

    /**
     * {@code Tracker}.
     */
    TRACKER("source.field.tracker"),

    /**
     * {@code Ticket number}.
     */
    TICKET_NUMBER("source.field.ticketNumber"),

    /**
     * {@code Ticket state}.
     */
    TICKET_STATE("source.field.ticketState"),

    /**
     * {@code Host and path}.
     */
    HOST_AND_PATH("source.field.hostAndPath"),

    /**
     * {@code Commit}.
     */
    COMMIT("source.field.commit"),

    /**
     * {@code Branch}.
     */
    BRANCH("source.field.branch"),

    /**
     * {@code Query}.
     */
    QUERY("source.field.query"),

    /**
     * {@code Captured on}.
     */
    CAPTURED_ON("source.field.capturedOn"),

    /**
     * {@code Depicts}.
     */
    DEPICTS("source.field.depicts"),

    /**
     * {@code Captured as}.
     */
    CAPTURED_AS("source.field.capturedAs"),

    /**
     * {@code Place}.
     */
    PLACE("source.field.place"),

    /**
     * {@code Medium}.
     */
    MEDIUM("source.field.medium"),

    /**
     * {@code Duration}.
     */
    DURATION("source.field.duration");

    private final String id;

    TechnicalField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
