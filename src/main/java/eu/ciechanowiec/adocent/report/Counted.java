package eu.ciechanowiec.adocent.report;

/**
 * An amount of something, written with the noun in the number the amount asks for.
 *
 * <p>A summary is read as a sentence, and a sentence reporting one error as {@code 1 errors} reads as
 * a defect of the tool rather than of the document.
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
        return this.amount() == ONE
            ? "%d %s".formatted(this.amount(), this.noun())
            : "%d %s%s".formatted(this.amount(), this.noun(), PLURAL);
    }
}
