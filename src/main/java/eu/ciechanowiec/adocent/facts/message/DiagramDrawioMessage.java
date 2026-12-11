package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages about a draw.io source embedded in an image.
 */
public enum DiagramDrawioMessage implements FindingWording {

    /**
     * A defect of the draw.io source embedded in an image, with the image and the page.
     */
    SOURCE("message.diagram.drawio.source"),

    /**
     * The page of a source that could not be read far enough to name it.
     */
    UNKNOWN_PAGE("message.diagram.drawio.unknownPage"),

    /**
     * A cell repeating the identifier of another cell.
     */
    DUPLICATE_ID("message.diagram.drawio.duplicateId"),

    /**
     * A cell naming a cell the source lacks.
     */
    MISSING_REFERENCE("message.diagram.drawio.reference"),

    /**
     * A cell within a cycle of parent references.
     */
    PARENT_CYCLE("message.diagram.drawio.hierarchy"),

    /**
     * A cell with an invalid geometry value.
     */
    GEOMETRY("message.diagram.drawio.geometry"),

    /**
     * A source that cannot be read, with the reason.
     */
    MALFORMED("message.diagram.drawio.malformed");

    private final String id;

    DiagramDrawioMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
