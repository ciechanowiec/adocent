package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the markup rules raise about anchors.
 */
public enum MarkupAnchorMessage implements FindingWording {

    /**
     * A reference label declared outside the bibliography entries.
     */
    LABEL_OUTSIDE_SOURCES("message.markup.anchorFormat.label"),

    /**
     * An anchor written with the anchor macro.
     */
    ANCHOR_MACRO("message.markup.anchorFormat.macro"),

    /**
     * An anchor written as a block ID attribute.
     */
    BLOCK_IDENTIFIER("message.markup.anchorFormat.blockIdentifier"),

    /**
     * An anchor identifier outside lowercase kebab case.
     */
    IDENTIFIER_CASE("message.markup.anchorFormat.identifier"),

    /**
     * An anchor declaration left open at the end of its line.
     */
    UNCLOSED("message.markup.anchorFormat.unclosed"),

    /**
     * An anchor standing apart from what it marks.
     */
    PLACEMENT("message.markup.anchorFormat.placement"),

    /**
     * A reftext attribute outside a bibliography entry anchor.
     */
    REFTEXT("message.markup.anchorFormat.reftext"),

    /**
     * An anchor written inside a monospaced span.
     */
    ANCHOR_IN_CODE("message.markup.anchorInCodeSpan.anchor"),

    /**
     * A footnote macro written inside a monospaced span.
     */
    FOOTNOTE_IN_CODE("message.markup.anchorInCodeSpan.footnote");

    private final String id;

    MarkupAnchorMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
