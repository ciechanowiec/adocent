package eu.ciechanowiec.adocent.report;

import java.util.Locale;

/**
 * The size of a produced file, written the way a file browser writes it.
 *
 * <p>The units count in thousands rather than in multiples of 1024, because the number is read beside
 * the size the operating system reports for the same file and the two should agree.
 *
 * @param amount how many bytes the file holds
 */
record Bytes(long amount) {

    private static final long THOUSAND = 1000;

    /**
     * Writes the size.
     *
     * @return the size in the largest unit that leaves a number a person reads at a glance
     */
    String written() {
        if (this.amount() < THOUSAND) {
            return String.format(Locale.ROOT, "%d B", this.amount());
        }
        return this.amount() < THOUSAND * THOUSAND
            ? String.format(Locale.ROOT, "%.1f kB", (double) this.amount() / THOUSAND)
            : String.format(
                Locale.ROOT, "%.1f MB", (double) this.amount() / (THOUSAND * THOUSAND)
            );
    }
}
