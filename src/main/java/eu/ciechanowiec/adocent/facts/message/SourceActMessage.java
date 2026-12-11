package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the source rules raise about a locator of a statutory unit.
 */
public enum SourceActMessage implements FindingWording {

    /**
     * An act locator that cannot be checked, with the reason.
     */
    ACT_UNVERIFIABLE("message.source.actLocation.unverifiable"),

    /**
     * A unit locator that cannot be checked against the units of the act, with the reason.
     */
    LOCATOR_UNVERIFIABLE("message.source.actLocation.locator"),

    /**
     * A quote absent from the named unit and from any one unit.
     */
    ACT_SCATTERED("message.source.actLocation.nowhere"),

    /**
     * A quote standing in other units than the locator names, with those units.
     */
    ACT_ELSEWHERE("message.source.actLocation.elsewhere"),

    /**
     * The reason that the archive holds no readable act body.
     */
    NO_ACT_BODY("message.source.actLocation.noBody"),

    /**
     * The reason that the locator is not a complete unit locator.
     */
    INCOMPLETE_LOCATOR("message.source.actLocation.incomplete"),

    /**
     * The reason that the archived format carries no unit boundaries.
     */
    UNSUPPORTED_FORMAT("message.source.actLocation.format"),

    /**
     * The reason that recognized text carries no reliable unit boundaries.
     */
    RECOGNIZED("message.source.actLocation.recognized"),

    /**
     * The reason that the act establishes no outer unit.
     */
    NO_OUTER_UNIT("message.source.actLocation.noOuterUnit"),

    /**
     * The reason that the locator begins with another unit than the outer unit of the act.
     */
    OUTER_UNIT("message.source.actLocation.outerUnit"),

    /**
     * The reason that the range of the locator runs backwards.
     */
    BACKWARDS("message.source.actLocation.backwards"),

    /**
     * The reason that the range crosses enclosing units the locator does not name.
     */
    CROSSES_PROVISIONS("message.source.actLocation.crosses"),

    /**
     * The reason that no heading establishes a unit the locator names.
     */
    UNIT_UNESTABLISHED("message.source.actLocation.unestablished"),

    /**
     * The reason that several headings establish a unit the locator names.
     */
    UNIT_AMBIGUOUS("message.source.actLocation.ambiguous");

    private final String id;

    SourceActMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
