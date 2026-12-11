package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the publication field group.
 */
public enum PublicationField implements SourceFieldName {

    /**
     * {@code Publisher}.
     */
    PUBLISHER("source.field.publisher"),

    /**
     * {@code Edition}.
     */
    EDITION("source.field.edition"),

    /**
     * The editor of the consulted publication.
     */
    EDITOR("source.field.editor"),

    /**
     * The consulted volume designation.
     */
    VOLUME("source.field.volume"),

    /**
     * {@code ISBN}.
     */
    ISBN("source.field.isbn"),

    /**
     * {@code DOI}.
     */
    DOI("source.field.doi"),

    /**
     * {@code Site}.
     */
    SITE("source.field.site"),

    /**
     * {@code Published on}.
     */
    PUBLISHED_ON("source.field.publishedOn"),

    /**
     * {@code Slides}.
     */
    SLIDES("source.field.slides"),

    /**
     * {@code Sheets}.
     */
    SHEETS("source.field.sheets"),

    /**
     * {@code Owner}.
     */
    OWNER("source.field.owner");

    private final String id;

    PublicationField(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
