package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the source rules raise about quotes, archived files and ruling references.
 */
public enum SourceMessage implements FindingWording {

    /**
     * A quote absent from the text extracted from its source.
     */
    QUOTE_MISSING("message.source.quoteFound.missing"),

    /**
     * A quote found only when a variant omission mark is read as an omission.
     */
    QUOTE_MISMARKED("message.source.quoteFound.omission"),

    /**
     * A quote absent from the text recognized in a picture or scan.
     */
    QUOTE_OCR("message.source.quoteOcr.unrecognized"),

    /**
     * A quote from a file that yields no text.
     */
    QUOTE_UNVERIFIABLE("message.source.quoteUnverifiable.unreadable"),

    /**
     * A recorded digest that differs from the digest of the archived file.
     */
    DIGEST_MISMATCH("message.source.digestMatches.mismatch"),

    /**
     * An archived source that the assessed commit does not hold as archived.
     */
    UNPINNED("message.source.gitPinned.unpinned"),

    /**
     * An archived source with line endings that the assessed commit stores otherwise.
     */
    LINE_ENDINGS("message.source.lineEndings.crlf"),

    /**
     * An archive path that leads to no regular file inside the source archive.
     */
    PATH_OUTSIDE("message.source.fileExists.path"),

    /**
     * A recorded sender that differs from the sender of the archived message.
     */
    SENDER_DIFFERS("message.source.emailFields.sender"),

    /**
     * A recorded sending time that differs from the time the archived message was sent.
     */
    SENT_DIFFERS("message.source.emailFields.sent"),

    /**
     * An archived message whose file name does not start with the time the message was sent.
     */
    EMAIL_NAME("message.source.emailArchiveName.name"),

    /**
     * A ruling database number or report-series reference written in prose or a citation.
     */
    RULING_REFERENCE("message.source.rulingReferences.prose"),

    /**
     * A ruling database number or report-series reference written in a ruling record.
     */
    RULING_REFERENCE_FIELD("message.source.fieldSchema.rulingReference");

    private final String id;

    SourceMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
