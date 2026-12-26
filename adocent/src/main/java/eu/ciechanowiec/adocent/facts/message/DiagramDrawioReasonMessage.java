package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the reasons a draw.io source embedded in an image cannot be read.
 */
public enum DiagramDrawioReasonMessage implements FindingWording {

    /**
     * A model without exactly one graph root.
     */
    GRAPH_ROOT("message.diagram.drawio.graphRoot"),

    /**
     * A page carrying two contradictory models.
     */
    PAGE_PAYLOADS("message.diagram.drawio.pagePayloads"),

    /**
     * A model that is not well-formed XML.
     */
    MALFORMED_XML("message.diagram.drawio.xml"),

    /**
     * A picture carrying more than one model.
     */
    PNG_PAYLOADS("message.diagram.drawio.pngPayloads"),

    /**
     * A picture with broken framing or checksums.
     */
    PNG_FRAMING("message.diagram.drawio.pngFraming"),

    /**
     * A picture whose last chunk is cut short.
     */
    PNG_TRUNCATED("message.diagram.drawio.pngTruncated"),

    /**
     * A picture chunk with an impossible length.
     */
    PNG_LENGTH("message.diagram.drawio.pngLength"),

    /**
     * A picture text chunk with an unknown compression method.
     */
    PNG_COMPRESSION("message.diagram.drawio.pngCompression"),

    /**
     * A wrapped cell whose identifiers disagree.
     */
    CELL_IDENTIFIERS("message.diagram.drawio.cellIdentifiers"),

    /**
     * Text that is not valid UTF-8.
     */
    UTF8("message.diagram.drawio.utf8"),

    /**
     * Text with a broken percent escape.
     */
    URI_ENCODING("message.diagram.drawio.uriEncoding"),

    /**
     * A page that is not valid base64.
     */
    BASE64("message.diagram.drawio.base64"),

    /**
     * Compressed data that ends early or runs on.
     */
    TRAILING_DATA("message.diagram.drawio.trailingData"),

    /**
     * Compressed data that cannot be inflated.
     */
    COMPRESSED_DATA("message.diagram.drawio.compressedData");

    private final String id;

    DiagramDrawioReasonMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
