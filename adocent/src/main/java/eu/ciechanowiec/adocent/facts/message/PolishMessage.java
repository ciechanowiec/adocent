package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the Polish rules raise about wording, headings and notation.
 */
public enum PolishMessage implements FindingWording {

    /**
     * A filler phrase.
     */
    FILLER("message.polish.badWords.filler"),

    /**
     * A variant of a statutory company form abbreviation.
     */
    COMPANY_FORM("message.polish.companyFormAbbreviation.form"),

    /**
     * A spelling variant the document did not choose.
     */
    SPELLING_VARIANT("message.polish.consistentSpelling.variant"),

    /**
     * The currency code outside a table cell.
     */
    CURRENCY_CODE("message.polish.currencyCode.code"),

    /**
     * A short name introduced with introductory wording.
     */
    DEFINITION_DIRECT("message.polish.definitionForm.direct"),

    /**
     * A short name whose nominative form is ambiguous.
     */
    DEFINITION_NOMINATIVE("message.polish.definitionForm.nominative"),

    /**
     * A heading outside sentence case.
     */
    HEADING_CASE("message.polish.headingSentenceCase.case"),

    /**
     * A heading worded as a question.
     */
    QUESTION_HEADING("message.polish.interrogativeHeadings.opening"),

    /**
     * A comma after an opening phrase without a verb.
     */
    OPENING_COMMA("message.polish.openingPhraseComma.comma"),

    /**
     * An ordinal number written without its period.
     */
    ORDINAL_PERIOD("message.polish.ordinalPeriod.period"),

    /**
     * A copula that disagrees with its subject in number.
     */
    COPULA_NUMBER("message.polish.subjectVerbAgreement.copula"),

    /**
     * A misspelled fixed phrase.
     */
    FIXED_PHRASE("message.polish.substitutions.phrase");

    private final String id;

    PolishMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
