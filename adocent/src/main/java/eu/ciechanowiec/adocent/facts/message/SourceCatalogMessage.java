package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the value forms and access classes of the source record catalog, as findings name them.
 */
public enum SourceCatalogMessage implements FindingWording {

    /**
     * The form of a text field.
     */
    SHAPE_TEXT("message.source.shape.text"),

    /**
     * The form of a date field, with a full date and a month example.
     */
    SHAPE_PARTIAL_DATE("message.source.shape.partialDate"),

    /**
     * The form of a year field.
     */
    SHAPE_YEAR("message.source.shape.year"),

    /**
     * The form of an archive path field.
     */
    SHAPE_PATH("message.source.shape.path"),

    /**
     * The form of a digest field.
     */
    SHAPE_DIGEST("message.source.shape.digest"),

    /**
     * The form of a web address field.
     */
    SHAPE_ADDRESS("message.source.shape.address"),

    /**
     * The form of a status field, with its two labels.
     */
    SHAPE_STANDING("message.source.shape.standing"),

    /**
     * The form of a mailbox field.
     */
    SHAPE_MAILBOX("message.source.shape.mailbox"),

    /**
     * The form of a time field, with a full date example.
     */
    SHAPE_MOMENT("message.source.shape.moment"),

    /**
     * The form of a duration field.
     */
    SHAPE_DURATION("message.source.shape.duration"),

    /**
     * The name of the class of an archived file.
     */
    CLASS_ARCHIVED_FILE("message.source.class.archivedFile"),

    /**
     * The name of the class of a web source.
     */
    CLASS_WEB_SOURCE("message.source.class.webSource"),

    /**
     * The name of the class of a writing request.
     */
    CLASS_REQUEST("message.source.class.request"),

    /**
     * The name of the class of a source that cannot be archived.
     */
    CLASS_NOT_ARCHIVABLE("message.source.class.notArchivable");

    private final String id;

    SourceCatalogMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
