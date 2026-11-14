package eu.ciechanowiec.adocent.facts;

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
    FIELD("message.common.field");

    private final String id;

    CommonMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
