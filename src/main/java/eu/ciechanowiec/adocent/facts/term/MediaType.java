package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the media type group.
 */
public enum MediaType implements SourceType {

    /**
     * {@code Presentation}.
     */
    PRESENTATION("source.type.presentation"),

    /**
     * {@code Workbook}.
     */
    WORKBOOK("source.type.workbook"),

    /**
     * Output captured from a system.
     */
    SYSTEM_OUTPUT("source.type.systemOutput"),

    /**
     * {@code Image}.
     */
    IMAGE("source.type.image"),

    /**
     * {@code Recording}.
     */
    RECORDING("source.type.recording");

    private final String id;

    MediaType(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
