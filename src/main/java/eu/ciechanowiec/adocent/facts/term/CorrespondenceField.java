package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the correspondence field group.
 */
public enum CorrespondenceField implements SourceFieldName {

    /**
     * {@code Participants}.
     */
    PARTICIPANTS("source.field.participants"),

    /**
     * {@code Platform}.
     */
    PLATFORM("source.field.platform"),

    /**
     * {@code Sender}.
     */
    SENDER("source.field.sender"),

    /**
     * {@code Addressee}.
     */
    ADDRESSEE("source.field.addressee"),

    /**
     * {@code Sent on}.
     */
    SENT_ON("source.field.sentOn"),

    /**
     * {@code Time range}.
     */
    TIME_RANGE("source.field.timeRange"),

    /**
     * {@code Subject}.
     */
    SUBJECT("source.field.subject"),

    /**
     * {@code Recipients}.
     */
    RECIPIENTS("source.field.recipients"),

    /**
     * {@code Held on}.
     */
    HELD_ON("source.field.heldOn"),

    /**
     * {@code Recorder}.
     */
    RECORDER("source.field.recorder");

    private final String id;

    CorrespondenceField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
