package eu.ciechanowiec.adocent.facts;

/**
 * Stable identities of the messages the citation rules raise about the bibliography section.
 */
public enum CitationBibliographyMessage implements FindingWording {

    /**
     * A bibliography written in the native AsciiDoc form.
     */
    NATIVE_BIBLIOGRAPHY("message.citation.bibliographyFormat.native"),

    /**
     * A bibliography anchor with no heading under it.
     */
    HEADLESS_ANCHOR("message.citation.bibliographyFormat.headless"),

    /**
     * Source records without their marked section.
     */
    UNMARKED_SECTION("message.citation.bibliographyFormat.unmarked"),

    /**
     * A bibliography anchor separated from its heading.
     */
    DETACHED_ANCHOR("message.citation.bibliographyFormat.detached"),

    /**
     * A bibliography section with another title.
     */
    SECTION_TITLE("message.citation.bibliographyFormat.title"),

    /**
     * A section between the bibliography and the closing section.
     */
    SECTION_BETWEEN("message.citation.bibliographyFormat.between"),

    /**
     * A bibliography after the closing section.
     */
    DISPLACED_BIBLIOGRAPHY("message.citation.bibliographyFormat.displaced"),

    /**
     * A section after a bibliography that closes the document.
     */
    TRAILING_SECTION("message.citation.bibliographyFormat.trailing"),

    /**
     * A line in the bibliography that is neither an entry nor a field.
     */
    FOREIGN_LINE("message.citation.bibliographyFormat.foreign"),

    /**
     * A reference label that an earlier entry carries.
     */
    REPEATED_LABEL("message.citation.bibliographyFormat.repeatedLabel"),

    /**
     * A source record outside the bibliography.
     */
    RECORD_OUTSIDE("message.citation.bibliographyFormat.recordOutside"),

    /**
     * A source record without its anchored outer item.
     */
    RECORD_ITEM("message.citation.bibliographyFormat.recordItem");

    private final String id;

    CitationBibliographyMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
