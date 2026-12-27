package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the markup rules raise about monospaced spans and inline formatting.
 */
public enum MarkupCodeMessage implements FindingWording {

    /**
     * An odd number of asterisks inside a monospaced span.
     */
    ODD_ASTERISKS("message.markup.asteriskInCode.odd"),

    /**
     * An odd number of hash characters inside a monospaced span.
     */
    ODD_HASHES("message.markup.hashInCode.odd"),

    /**
     * An odd number of underscores inside a monospaced span.
     */
    ODD_UNDERSCORES("message.markup.underscoreInCode.odd"),

    /**
     * A run of plus signs as the whole content of a monospaced span.
     */
    PLUS_RUN("message.markup.plusDelimiterInCode.run"),

    /**
     * A monospaced address joined to the text after it.
     */
    JOINED_ADDRESS("message.markup.autolinkBoundary.joined"),

    /**
     * A footnote macro directly after a span held by one mark.
     */
    JOINED_FOOTNOTE("message.markup.footnoteBoundary.joined"),

    /**
     * A description list term that opens a monospaced span it never closes.
     */
    SPLIT_TERM("message.markup.splitCodeDlist.unclosed"),

    /**
     * A monospaced span wrapped in italics.
     */
    CODE_IN_ITALICS("message.markup.codeInItalics.wrapped"),

    /**
     * Unconstrained italics opening directly after a letter.
     */
    ITALICS_IN_WORD("message.markup.italicsInsideWord.opening"),

    /**
     * A span held by one mark directly before a letter or digit.
     */
    JOINED_MARK("message.markup.markBoundary.joined"),

    /**
     * Raised or lowered digits joined to the next word.
     */
    JOINED_SCRIPT("message.markup.scriptBoundary.joined"),

    /**
     * Bold outside a numbered-item header.
     */
    BOLD("message.markup.inlineFormatting.bold"),

    /**
     * A formatting role outside the three inline roles.
     */
    FORMATTING_ROLE("message.markup.inlineFormatting.role");

    private final String id;

    MarkupCodeMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
