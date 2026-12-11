package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the citation rules raise about one bibliography entry.
 */
public enum CitationEntryMessage implements FindingWording {

    /**
     * An entry without a valid one-line anchor.
     */
    ENTRY_ANCHOR("message.citation.bibliographyFormat.anchor"),

    /**
     * An entry anchor outside lowercase kebab case.
     */
    ANCHOR_CASE("message.citation.bibliographyFormat.anchorCase"),

    /**
     * An entry without a reference label.
     */
    NO_LABEL("message.citation.bibliographyFormat.noLabel"),

    /**
     * A reference label that repeats the anchor.
     */
    LABEL_REPEATS_ANCHOR("message.citation.bibliographyFormat.labelRepeatsAnchor"),

    /**
     * An entry item that is not its italicized reference label.
     */
    ITEM_LABEL("message.citation.bibliographyFormat.itemLabel"),

    /**
     * Entry fields that do not open with their style line.
     */
    FIELDS_OPENING("message.citation.bibliographyFormat.fieldsOpening"),

    /**
     * A source-fields role outside the entry's description list.
     */
    FIELDS_ROLE("message.citation.bibliographyFormat.fieldsRole"),

    /**
     * Source fields that are not one attached description list.
     */
    FIELDS_LIST("message.citation.bibliographyFormat.fieldsList"),

    /**
     * A source field written twice in one entry.
     */
    FIELD_TWICE("message.citation.bibliographyFormat.fieldTwice"),

    /**
     * A source field that does not occupy its own line.
     */
    FIELD_LINE("message.citation.bibliographyFormat.fieldLine");

    private final String id;

    CitationEntryMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
