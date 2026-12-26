package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the markup rules raise about typed characters.
 */
public enum MarkupCharacterMessage implements FindingWording {

    /**
     * A curly quotation mark.
     */
    CURLY_QUOTE("message.markup.noCurlyQuotes.curly"),

    /**
     * A low single quotation mark typed in place of a comma.
     */
    LOW_SINGLE_QUOTE("message.markup.noCurlyQuotes.comma"),

    /**
     * An AsciiDoc curly quotation mark.
     */
    NOTATION_QUOTE("message.markup.noCurlyQuotes.notationQuote"),

    /**
     * An AsciiDoc curly apostrophe.
     */
    NOTATION_APOSTROPHE("message.markup.noCurlyQuotes.notationApostrophe"),

    /**
     * A dash character.
     */
    DASH("message.markup.noDashes.dash"),

    /**
     * A double hyphen that renders as a dash.
     */
    DOUBLE_HYPHEN("message.markup.noDashes.doubleHyphen"),

    /**
     * The single-character ellipsis.
     */
    ELLIPSIS("message.markup.noUnicodeEllipsis.character"),

    /**
     * A comma written as a character reference.
     */
    CODED_COMMA("message.markup.codedComma.reference"),

    /**
     * A character the source does not show, with the advice for it.
     */
    HIDDEN("message.markup.noBreakSpace.hidden"),

    /**
     * The advice for a hidden space.
     */
    TYPE_SPACE("message.markup.noBreakSpace.typeSpace"),

    /**
     * The advice for a hidden character that is no space.
     */
    DELETE("message.markup.noBreakSpace.delete"),

    /**
     * Spaces or tabs ending a source line, with how many there are.
     */
    TRAILING_WHITESPACE("message.markup.trailingWhitespace.line"),

    /**
     * A misspelled word in wording marked as Polish.
     */
    MISSPELLED_POLISH("message.markup.languageSpanSpelling.polish"),

    /**
     * A misspelled word in wording marked as English.
     */
    MISSPELLED_ENGLISH("message.markup.languageSpanSpelling.english");

    private final String id;

    MarkupCharacterMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
