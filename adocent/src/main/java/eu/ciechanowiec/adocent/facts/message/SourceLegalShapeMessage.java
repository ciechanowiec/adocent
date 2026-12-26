package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the value forms of the legal fields of the source record catalog, as findings name them.
 */
public enum SourceLegalShapeMessage implements FindingWording {

    /**
     * The form of an act standing field.
     */
    SHAPE_ACT_STANDING("message.source.shape.actStanding"),

    /**
     * The form of an act character field.
     */
    SHAPE_ACT_CHARACTER("message.source.shape.actCharacter"),

    /**
     * The form of a finality field.
     */
    SHAPE_FINALITY("message.source.shape.finality"),

    /**
     * The form of an ELI field.
     */
    SHAPE_ELI("message.source.shape.eli"),

    /**
     * The form of a CELEX field.
     */
    SHAPE_CELEX("message.source.shape.celex"),

    /**
     * The form of an ECLI field.
     */
    SHAPE_ECLI("message.source.shape.ecli"),

    /**
     * The form of a legal form field.
     */
    SHAPE_LEGAL_FORM("message.source.shape.legalForm"),

    /**
     * The form of a promulgation field.
     */
    SHAPE_PROMULGATION("message.source.shape.promulgation"),

    /**
     * The form of a field listing promulgations.
     */
    SHAPE_PROMULGATION_LIST("message.source.shape.promulgationList"),

    /**
     * The form of a case signature field.
     */
    SHAPE_CASE_SIGNATURE("message.source.shape.caseSignature");

    private final String id;

    SourceLegalShapeMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
