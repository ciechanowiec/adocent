package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the structure rules raise about the document as a whole.
 */
public enum StructureMessage implements FindingWording {

    /**
     * A required document fragment written more than once.
     */
    FRAGMENT_REPEATED("message.structure.requiredFragment.repeated"),

    /**
     * A required document fragment written outside its place.
     */
    FRAGMENT_MISPLACED("message.structure.requiredFragment.misplaced"),

    /**
     * A required document fragment the document lacks.
     */
    FRAGMENT_MISSING("message.structure.requiredFragment.missing"),

    /**
     * A required document fragment whose text differs, with the line it requires.
     */
    FRAGMENT_CHANGED("message.structure.requiredFragment.changed"),

    /**
     * A document header without the language declaration it requires after the header fragment,
     * with that declaration.
     */
    HEADER_LANGUAGE("message.structure.documentHeader.language"),

    /**
     * A later declaration of an attribute the document header already sets, named.
     */
    HEADER_REDECLARED("message.structure.documentHeader.redeclared"),

    /**
     * The HTML preamble fragment without a blank line on each side.
     */
    PREAMBLE_SEPARATION("message.structure.htmlPreamble.separation"),

    /**
     * A document attribute that the conversion sets from the configuration file.
     */
    CONFIGURED_ATTRIBUTE("message.structure.configuredAttribute.declared"),

    /**
     * A marked abstract with content before it.
     */
    ABSTRACT_POSITION("message.structure.abstractPosition.late"),

    /**
     * A table with columns no nonblank header covers, listed.
     */
    TABLE_HEADERS("message.structure.tableHeaders.uncovered");

    private final String id;

    StructureMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
