package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the marker wording group.
 */
public enum MarkerWording implements FixedWording {

    /**
     * {@code draft}.
     */
    STATUS_DRAFT("source.status.draft"),

    /**
     * {@code final}.
     */
    STATUS_FINAL("source.status.final"),

    /**
     * {@code unknown}.
     */
    UNKNOWN("source.value.unknown"),

    /**
     * {@code Sources}.
     */
    SOURCES("source.heading"),

    /**
     * {@code Inferred from:}.
     */
    INFERENCE("citation.inferencePrefix"),

    /**
     * {@code Diagram of}.
     */
    DIAGRAM("diagram.titlePrefix"),

    /**
     * {@code (continued)}.
     */
    CONTINUATION("rendering.footnoteContinuation");

    private final String id;

    MarkerWording(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
