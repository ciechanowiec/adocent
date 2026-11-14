package eu.ciechanowiec.adocent.facts;

/**
 * Stable identities of the messages the markup rules raise.
 */
public enum MarkupMessage implements FindingWording {

    /**
     * A defined name written in another case than its definition.
     */
    DEFINITION_CASE("message.markup.definitionUse.case"),

    /**
     * A link showing a defined name that targets another anchor than the definition.
     */
    DEFINITION_TARGET("message.markup.definitionUse.target"),

    /**
     * The first explicit use of a defined term in a paragraph without a link to the definition.
     */
    DEFINITION_FIRST_USE("message.markup.definitionUse.firstUse");

    private final String id;

    MarkupMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
