package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the wording adocent adds to the findings of LanguageTool.
 */
public enum LanguageToolMessage implements FindingWording {

    /**
     * A word of the other language written without a language mark.
     */
    FOREIGN_WORD("message.languageTool.foreignWord"),

    /**
     * A word after a label naming its language, written without a language mark.
     */
    LABELLED_WORD("message.languageTool.labelledWord"),

    /**
     * The Latin language, as a label names it.
     */
    LATIN("message.languageTool.latin"),

    /**
     * The German language, as a label names it.
     */
    GERMAN("message.languageTool.german"),

    /**
     * The French language, as a label names it.
     */
    FRENCH("message.languageTool.french"),

    /**
     * The English language, as a label names it.
     */
    ENGLISH("message.languageTool.english"),

    /**
     * The Polish language, as a label names it.
     */
    POLISH("message.languageTool.polish"),

    /**
     * A technical literal written outside monospace.
     */
    TECHNICAL_LITERAL("message.languageTool.technicalLiteral"),

    /**
     * A misspelled word inside a technical literal.
     */
    LITERAL_TYPO("message.languageTool.literalTypo");

    private final String id;

    LanguageToolMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
