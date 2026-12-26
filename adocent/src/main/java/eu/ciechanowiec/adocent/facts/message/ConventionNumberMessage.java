package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the convention rules raise about numbers, amounts and calculations.
 */
public enum ConventionNumberMessage implements FindingWording {

    /**
     * An amount whose digits and words state different numbers.
     */
    AMOUNT_WORDS("message.convention.amountInWords.disagreement"),

    /**
     * A value rounded to fewer decimal places than its claim needs.
     */
    DECIMAL_PLACES("message.convention.decimalPlaces.rounded"),

    /**
     * A number written outside the convention, with the reason.
     */
    NUMBER_WRITE("message.convention.numberFormat.write"),

    /**
     * The reason a whole amount takes no closing dash.
     */
    WHOLE_AMOUNT("message.convention.numberFormat.wholeAmount"),

    /**
     * The reason Polish groups digits with spaces.
     */
    POLISH_PERIODS("message.convention.numberFormat.polishPeriods"),

    /**
     * The reason Polish writes four digits without a separator.
     */
    POLISH_FOUR_DIGITS("message.convention.numberFormat.polishFourDigits"),

    /**
     * The reason Polish writes a decimal comma.
     */
    POLISH_DECIMAL_COMMA("message.convention.numberFormat.polishDecimalComma"),

    /**
     * The reason Polish groups only from five digits.
     */
    POLISH_FIVE_DIGITS("message.convention.numberFormat.polishFiveDigits"),

    /**
     * The reason Polish groups five or more digits.
     */
    POLISH_GROUPING("message.convention.numberFormat.polishGrouping"),

    /**
     * The reason English groups digits with commas rather than periods.
     */
    ENGLISH_PERIODS("message.convention.numberFormat.englishPeriods"),

    /**
     * The reason English writes a decimal point.
     */
    ENGLISH_DECIMAL_POINT("message.convention.numberFormat.englishDecimalPoint"),

    /**
     * The reason English groups digits with commas rather than spaces.
     */
    ENGLISH_SPACES("message.convention.numberFormat.englishSpaces"),

    /**
     * The reason English groups four or more digits.
     */
    ENGLISH_GROUPING("message.convention.numberFormat.englishGrouping"),

    /**
     * A stated value that its written calculation contradicts.
     */
    CALCULATION_STATED("message.convention.arithmetic.stated"),

    /**
     * Two equated calculations that give different values.
     */
    CALCULATION_EQUATED("message.convention.arithmetic.equated"),

    /**
     * A calculated value that six decimal places do not hold exactly.
     */
    APPROXIMATE("message.convention.arithmetic.approximate");

    private final String id;

    ConventionNumberMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
