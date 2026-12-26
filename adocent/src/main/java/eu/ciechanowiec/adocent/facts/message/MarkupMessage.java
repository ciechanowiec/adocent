package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the markup rules raise about defined terms and cross-references.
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
    DEFINITION_FIRST_USE("message.markup.definitionUse.firstUse"),

    /**
     * A cross-reference to an anchor the document never declares.
     */
    UNDECLARED_TARGET("message.markup.xrefTargets.undeclared"),

    /**
     * A cross-reference to an anchor the conditionals remove under a conversion profile.
     */
    PROFILE_TARGET("message.markup.xrefTargets.profile"),

    /**
     * A cross-reference to the heading of the section it stands in.
     */
    OWN_SECTION("message.markup.selfReference.ownSection"),

    /**
     * A section reference with a qualifier on both sides or none.
     */
    SECTION_QUALIFIER("message.markup.sectionReferenceQualifier.qualifier"),

    /**
     * A directional reference whose target stands outside its paragraph or list.
     */
    DIRECTIONAL("message.markup.referenceLocality.directional"),

    /**
     * An internal reference written in the angle-bracket form.
     */
    ANGLE_BRACKETS("message.markup.internalReferences.angleBrackets"),

    /**
     * A reference to an identifier generated from a heading.
     */
    GENERATED_IDENTIFIER("message.markup.explicitAnchors.generated"),

    /**
     * A cross-reference whose link text is whitespace only.
     */
    BLANK_LINK_TEXT("message.markup.anchorReferenceText.blank"),

    /**
     * A cross-reference to an anchor other than a section without link text.
     */
    MISSING_LINK_TEXT("message.markup.anchorReferenceText.missing");

    private final String id;

    MarkupMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
