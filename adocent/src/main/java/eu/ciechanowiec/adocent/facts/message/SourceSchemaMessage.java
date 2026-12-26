package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the source rules raise about the fields of a source entry.
 */
public enum SourceSchemaMessage implements FindingWording {

    /**
     * An entry without its title field.
     */
    TITLE_REQUIRED("message.source.typeSchema.title"),

    /**
     * A field with nothing in it.
     */
    FIELD_BLANK("message.source.typeSchema.blank"),

    /**
     * An entry naming a type outside the closed type catalog, with the catalog.
     */
    TYPE_UNKNOWN("message.source.typeSchema.unknownType"),

    /**
     * An entry without its type field, with the closed type catalog.
     */
    TYPE_MISSING("message.source.typeSchema.noType"),

    /**
     * A field the entry does not have, with the fields it has.
     */
    FIELD_UNKNOWN("message.source.typeSchema.unknownField"),

    /**
     * A field written out of the order of the entry, with that order.
     */
    FIELD_ORDER("message.source.typeSchema.order"),

    /**
     * A field the type and the class of the entry require.
     */
    FIELD_LACKING("message.source.typeSchema.lacking"),

    /**
     * A field value outside the form the field takes, with that form.
     */
    VALUE_SHAPE("message.source.fieldSchema.shape"),

    /**
     * A class field stating the unknown marker.
     */
    CLASS_FIELD_UNKNOWN("message.source.fieldSchema.unknownAccess"),

    /**
     * An optional field stating the unknown marker.
     */
    OPTIONAL_UNKNOWN("message.source.fieldSchema.optionalUnknown"),

    /**
     * An entry stating no class fields, with the classes.
     */
    NO_CLASS("message.source.classSchema.none"),

    /**
     * An entry carrying the fields of several classes, with those classes.
     */
    MIXED_CLASSES("message.source.classSchema.mixed"),

    /**
     * The words joining the names of mixed classes.
     */
    CLASS_JOINER("message.source.classSchema.joiner"),

    /**
     * An entry whose type requires its standing to be stated.
     */
    STATUS_REQUIRED("message.source.statusRequired.missing"),

    /**
     * A legal identifier recorded under a type other than the legal type it belongs to.
     */
    TYPE_FOR_IDENTIFIER("message.source.typeSchema.legalType");

    private final String id;

    SourceSchemaMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
