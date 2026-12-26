package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the convention rules raise about dates, times and durations.
 */
public enum ConventionDateMessage implements FindingWording {

    /**
     * A time of day outside the twenty-four hour form.
     */
    TWELVE_HOUR_CLOCK("message.convention.clock.twelveHour"),

    /**
     * A lowercase meridiem marker without periods.
     */
    MERIDIEM_CASE("message.convention.dateCase.lowercase"),

    /**
     * A date outside the Polish date convention.
     */
    POLISH_DATE_FORM("message.convention.dateFormat.polishForm"),

    /**
     * A date outside the English date convention.
     */
    ENGLISH_DATE_FORM("message.convention.dateFormat.englishForm"),

    /**
     * A Polish date whose year no marker closes.
     */
    UNMARKED_YEAR("message.convention.dateFormat.unmarkedYear"),

    /**
     * A Polish date whose year the word roku closes.
     */
    WORDED_YEAR("message.convention.dateFormat.wordedYear"),

    /**
     * Twelve o'clock with a meridiem marker.
     */
    MIDNIGHT("message.convention.dateMidnight.ambiguous"),

    /**
     * A part of the day that the meridiem marker already names.
     */
    PART_OF_DAY("message.convention.dateRedundancy.partOfDay"),

    /**
     * A meridiem marker without a space before it.
     */
    MERIDIEM_SPACING("message.convention.dateSpacing.marker"),

    /**
     * A duration without ISO 8601 notation or explicit units.
     */
    DURATION("message.convention.duration.notation");

    private final String id;

    ConventionDateMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
