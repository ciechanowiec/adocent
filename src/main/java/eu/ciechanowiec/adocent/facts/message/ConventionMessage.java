package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the convention rules raise about punctuation, units and endings.
 */
public enum ConventionMessage implements FindingWording {

    /**
     * An acronym with periods between its letters.
     */
    ACRONYM_PERIODS("message.convention.acronymPeriods.period"),

    /**
     * An amount with both the currency symbol and the currency name.
     */
    CURRENCY_SYMBOL_AND_NAME("message.convention.currency.symbolAndName"),

    /**
     * A plural ending in parentheses.
     */
    PLURAL_ENDING("message.convention.optionalPlurals.plural"),

    /**
     * An alternative ending in parentheses.
     */
    ALTERNATIVE_ENDING("message.convention.optionalPlurals.ending"),

    /**
     * A comma or period outside an English quotation mark.
     */
    PUNCTUATION_OUTSIDE("message.convention.quotePunctuation.outside"),

    /**
     * The punctuation of a sentence inside a Polish quotation mark.
     */
    PUNCTUATION_INSIDE("message.convention.quotePunctuation.inside"),

    /**
     * A range introduced with a word the dash carries.
     */
    RANGE_WORD("message.convention.ranges.word"),

    /**
     * Sentences separated by something other than one space.
     */
    SENTENCE_SPACING("message.convention.sentenceSpacing.separator"),

    /**
     * A number and its unit without a non-breaking space.
     */
    UNIT_SPACE("message.convention.units.space");

    private final String id;

    ConventionMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
