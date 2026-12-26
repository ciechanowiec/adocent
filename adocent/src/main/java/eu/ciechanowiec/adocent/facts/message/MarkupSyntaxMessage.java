package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the reasons a source block breaks the syntax of its declared language.
 */
public enum MarkupSyntaxMessage implements FindingWording {

    /**
     * Content that does not parse as JSON.
     */
    JSON_INVALID("message.markup.sourceSyntax.jsonInvalid"),

    /**
     * Content that holds no JSON value.
     */
    JSON_EMPTY("message.markup.sourceSyntax.jsonEmpty"),

    /**
     * Content that holds a second JSON value.
     */
    JSON_SECOND("message.markup.sourceSyntax.jsonSecond"),

    /**
     * A JSON fault with the content line and column it stands at.
     */
    JSON_POSITION("message.markup.sourceSyntax.jsonPosition"),

    /**
     * HTTP content that frames as messages under no line ending.
     */
    HTTP_UNFRAMED("message.markup.sourceSyntax.httpUnframed"),

    /**
     * A message sending Transfer-Encoding and Content-Length together.
     */
    BOTH_LENGTHS("message.markup.sourceSyntax.bothLengths"),

    /**
     * A Transfer-Encoding in an HTTP/1.0 message.
     */
    CODING_IN_OLD_VERSION("message.markup.sourceSyntax.codingInOldVersion"),

    /**
     * A Content-Length that is not one decimal length.
     */
    LENGTH_VALUE("message.markup.sourceSyntax.lengthValue"),

    /**
     * A request Transfer-Encoding that does not end with chunked.
     */
    UNCHUNKED_REQUEST("message.markup.sourceSyntax.unchunkedRequest"),

    /**
     * A body shorter than its Content-Length.
     */
    SHORT_BODY("message.markup.sourceSyntax.shortBody"),

    /**
     * A malformed chunk-size line.
     */
    CHUNK_SIZE("message.markup.sourceSyntax.chunkSize"),

    /**
     * Chunk data that does not match its chunk size.
     */
    CHUNK_DATA("message.markup.sourceSyntax.chunkData"),

    /**
     * Content after an unframed request that starts no message.
     */
    AFTER_UNFRAMED("message.markup.sourceSyntax.afterUnframed"),

    /**
     * Content after a complete message that starts no message.
     */
    AFTER_MESSAGE("message.markup.sourceSyntax.afterMessage"),

    /**
     * A header section that no empty line ends.
     */
    UNENDED_HEADER("message.markup.sourceSyntax.unendedHeader"),

    /**
     * A field line continued by obsolete line folding.
     */
    FOLDED_FIELD("message.markup.sourceSyntax.foldedField"),

    /**
     * A malformed field line.
     */
    MALFORMED_FIELD("message.markup.sourceSyntax.malformedField");

    private final String id;

    MarkupSyntaxMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
