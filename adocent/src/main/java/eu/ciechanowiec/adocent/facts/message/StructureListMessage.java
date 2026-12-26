package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the structure rules raise about list markup.
 */
public enum StructureListMessage implements FindingWording {

    /**
     * A deeper list after an attached paragraph without its extra plus line.
     */
    CONTINUATION_CONTENT("message.structure.continuationContent.plus"),

    /**
     * A list item written directly under a paragraph.
     */
    GLUED_ITEM("message.structure.gluedListItem.glued"),

    /**
     * A list of one item.
     */
    LONE_ITEM("message.structure.loneListItem.lone"),

    /**
     * A list item opening with a note label.
     */
    INLINE_NOTE("message.structure.inlineLabel.note"),

    /**
     * A list item opening with an inline label.
     */
    INLINE_LABEL("message.structure.inlineLabel.label"),

    /**
     * A continuation plus with no list item open above it.
     */
    ORPHAN_CONTINUATION("message.structure.orphanContinuation.plus"),

    /**
     * An ordered list nested deeper than seven levels.
     */
    DEPTH_EXCEEDED("message.structure.numberingDepth.depth"),

    /**
     * A list marker that does not match its nesting level.
     */
    LEVEL_MARKER("message.structure.numberingDepth.marker"),

    /**
     * An ordered list marker of more than seven dots.
     */
    MARKER_DOTS("message.structure.numberingDepth.dots"),

    /**
     * An unordered list marker.
     */
    UNORDERED("message.structure.numberingDepth.unordered"),

    /**
     * A list marker written as a number or a letter.
     */
    EXPLICIT_NUMBER("message.structure.numberingDepth.explicit");

    private final String id;

    StructureListMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
