package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.facts.Language;

/**
 * A measurement of a document stated to one decimal place.
 *
 * <p>A mean and an index are not whole numbers, and a rule that reported one figure while comparing
 * another would tell a reader their document is over a cap it reads as being under. Both the
 * comparison and the message therefore read the same rounded figure, held here in tenths so that it
 * is compared and written as whole numbers and reads the same wherever the run is started from.
 *
 * @param value the measurement as it was computed
 */
record RoundedMean(double value) {

    private static final int TENTHS = 10;

    /**
     * Says whether the measurement stands above a cap.
     *
     * @param cap the highest value the rule allows
     * @return whether the rounded measurement is above the cap
     */
    boolean above(int cap) {
        return this.tenths() > (long) cap * TENTHS;
    }

    /**
     * Writes the measurement as a reader of the language reads it, with a decimal point in English
     * and a decimal comma in Polish.
     *
     * @param language the language of the message the measurement stands in
     * @return the rounded measurement, with its one decimal place
     */
    String written(Language language) {
        long counted = this.tenths();
        return "%d%s%d".formatted(counted / TENTHS, language == Language.POLISH ? "," : ".", counted % TENTHS);
    }

    private long tenths() {
        return Math.round(this.value() * TENTHS);
    }
}
