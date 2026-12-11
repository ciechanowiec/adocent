package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the diagram rules raise.
 */
public enum DiagramMessage implements FindingWording {

    /**
     * An arrow with a head at each end.
     */
    TWO_DIRECTIONS("message.diagram.arrowDirection.twoHeads"),

    /**
     * An arrow with an end that reaches no named element.
     */
    LOOSE_ARROW("message.diagram.arrowEndpoints.unnamed"),

    /**
     * A box line without a wall in a border column.
     */
    MISSING_WALL("message.diagram.boxAlignment.wall"),

    /**
     * A character outside ASCII in an English drawing.
     */
    ENGLISH_CHARACTER("message.diagram.charset.english"),

    /**
     * A character outside ASCII and the recognized Polish labels of a drawing.
     */
    POLISH_CHARACTER("message.diagram.charset.polish"),

    /**
     * A box corner without a wall above or below it.
     */
    LOOSE_CORNER("message.diagram.cornerSupport.corner"),

    /**
     * A box without a label.
     */
    UNLABELED_BOX("message.diagram.elementLabels.box"),

    /**
     * A connector junction with one attached segment.
     */
    LOOSE_JUNCTION("message.diagram.junctionSupport.junction"),

    /**
     * A lifeline drawn outside the column of its participant.
     */
    STRAY_LIFELINE("message.diagram.lifelineAlignment.column"),

    /**
     * A tab inside a drawing.
     */
    TAB("message.diagram.tabs.tab"),

    /**
     * A drawing line ending in whitespace.
     */
    TRAILING_SPACE("message.diagram.trailingSpace.space");

    private final String id;

    DiagramMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
