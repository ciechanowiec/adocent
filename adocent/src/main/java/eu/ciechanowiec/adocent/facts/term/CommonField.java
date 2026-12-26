package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the common field group.
 */
public enum CommonField implements SourceFieldName {

    /**
     * {@code Title}.
     */
    TITLE("source.field.title"),

    /**
     * {@code Type}.
     */
    TYPE("source.field.type"),

    /**
     * {@code Status}.
     */
    STATUS("source.field.status"),

    /**
     * {@code Author}.
     */
    AUTHOR("source.field.author"),

    /**
     * {@code Authors}.
     */
    AUTHORS("source.field.authors"),

    /**
     * {@code Date}.
     */
    DATE("source.field.date"),

    /**
     * {@code Year}.
     */
    YEAR("source.field.year"),

    /**
     * {@code Version}.
     */
    VERSION("source.field.version"),

    /**
     * {@code Identifier}.
     */
    IDENTIFIER("source.field.identifier"),

    /**
     * {@code Description}.
     */
    DESCRIPTION("source.field.description");

    private final String id;

    CommonField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
