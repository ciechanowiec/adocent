package eu.ciechanowiec.adocent.facts.term;

/**
 * Stable identities in the written type group.
 */
public enum WrittenType implements SourceType {

    /**
     * {@code Report}.
     */
    REPORT("source.type.report"),

    /**
     * {@code Specification}.
     */
    SPECIFICATION("source.type.specification"),

    /**
     * {@code Publication}.
     */
    PUBLICATION("source.type.publication"),

    /**
     * {@code Web page}.
     */
    WEB_PAGE("source.type.webPage"),

    /**
     * {@code Other}.
     */
    OTHER("source.type.other");

    private final String id;

    WrittenType(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
