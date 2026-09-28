package eu.ciechanowiec.adocent.report;

import java.util.Locale;

/**
 * An amount of something, written with the noun in the number the amount asks for.
 *
 * <p>A summary is read as a sentence, and a sentence reporting one error as {@code 1 errors} reads as
 * a defect of the tool rather than of the document. A large amount is written with its thousands
 * grouped, the same way wherever the run is started from.
 *
 * @param amount how many there are
 * @param noun   what there are that many of, in the singular
 */
record Counted(long amount, String noun) {

    private static final long ONE = 1;

    private static final String PLURAL = "s";

    /**
     * Writes the amount and the noun.
     *
     * @return the amount followed by the noun in the number the amount asks for
     */
    String written() {
        return String.format(
            Locale.ROOT, "%,d %s%s", this.amount(), this.noun(), this.amount() == ONE ? "" : PLURAL
        );
    }
}
