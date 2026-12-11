package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the access field group.
 */
public enum AccessField implements SourceFieldName {

    /**
     * {@code Archived as}.
     */
    ARCHIVED_AS("source.field.archivedAs"),

    /**
     * {@code SHA-256}.
     */
    SHA_256("source.field.sha256"),

    /**
     * {@code URL}.
     */
    URL("source.field.url"),

    /**
     * {@code Accessed}.
     */
    ACCESSED("source.field.accessed"),

    /**
     * {@code Access}.
     */
    ACCESS("source.field.access"),

    /**
     * {@code Request of}.
     */
    REQUEST_OF("source.field.requestOf"),

    /**
     * {@code By}.
     */
    BY("source.field.by"),

    /**
     * {@code Not archived}.
     */
    NOT_ARCHIVED("source.field.notArchived");

    private final String id;

    AccessField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
