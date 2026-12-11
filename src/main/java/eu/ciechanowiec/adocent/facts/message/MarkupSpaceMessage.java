package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the names of the characters the source does not show.
 */
public enum MarkupSpaceMessage implements FindingWording {

    /**
     * The name of the no-break space.
     */
    NO_BREAK_SPACE("message.markup.noBreakSpace.noBreakSpace"),

    /**
     * The name of the narrow no-break space.
     */
    NARROW_NO_BREAK_SPACE("message.markup.noBreakSpace.narrowNoBreakSpace"),

    /**
     * The name of the thin space.
     */
    THIN_SPACE("message.markup.noBreakSpace.thinSpace"),

    /**
     * The name of the figure space.
     */
    FIGURE_SPACE("message.markup.noBreakSpace.figureSpace"),

    /**
     * The name of the zero-width space.
     */
    ZERO_WIDTH_SPACE("message.markup.noBreakSpace.zeroWidthSpace"),

    /**
     * The name of the zero-width non-joiner.
     */
    ZERO_WIDTH_NON_JOINER("message.markup.noBreakSpace.zeroWidthNonJoiner"),

    /**
     * The name of the zero-width joiner.
     */
    ZERO_WIDTH_JOINER("message.markup.noBreakSpace.zeroWidthJoiner"),

    /**
     * The name of the word joiner.
     */
    WORD_JOINER("message.markup.noBreakSpace.wordJoiner"),

    /**
     * The name of the byte order mark.
     */
    BYTE_ORDER_MARK("message.markup.noBreakSpace.byteOrderMark"),

    /**
     * The name of the soft hyphen.
     */
    SOFT_HYPHEN("message.markup.noBreakSpace.softHyphen");

    private final String id;

    MarkupSpaceMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
