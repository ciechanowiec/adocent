package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the message wording that rules of several groups share.
 */
public enum CommonMessage implements FindingWording {

    /**
     * The written form and the form to write in its place.
     */
    WRITE_INSTEAD("message.common.writeInstead"),

    /**
     * The line an earlier occurrence stands at, in the same file.
     */
    AT_LINE("message.common.atLine"),

    /**
     * The line and the file an earlier occurrence stands at, in another file.
     */
    AT_FILE_LINE("message.common.atFileLine"),

    /**
     * A fixed label written in the other language than the document's.
     */
    DOCUMENT_WORDING("message.common.documentWording"),

    /**
     * A finding on a source field whose position the source does not keep.
     */
    FIELD("message.common.field"),

    /**
     * An ellipsis named as the mark a wording ends with.
     */
    ELLIPSIS_MARK("message.common.ellipsisMark"),

    /**
     * A period named as the mark a wording ends with.
     */
    PERIOD_MARK("message.common.periodMark"),

    /**
     * A colon named as the mark a wording ends with.
     */
    COLON_MARK("message.common.colonMark"),

    /**
     * A semicolon named as the mark a wording ends with.
     */
    SEMICOLON_MARK("message.common.semicolonMark"),

    /**
     * A comma named as the mark a wording ends with.
     */
    COMMA_MARK("message.common.commaMark"),

    /**
     * A question mark named as the mark a wording ends with.
     */
    QUESTION_MARK("message.common.questionMark"),

    /**
     * An exclamation mark named as the mark a wording ends with.
     */
    EXCLAMATION_MARK("message.common.exclamationMark"),

    /**
     * The word joining the last two items of a list.
     */
    AND("message.common.and");

    private final String id;

    CommonMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
