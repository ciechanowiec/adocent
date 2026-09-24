package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.CitedItem;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Where a quote found in an archived text file stands, measured against where its locator says.
 *
 * <p>The quote is already known to be in the file. What is asked here is only whether the lines the
 * locator names carry it whole: a quote that is in the file on other lines is support the reader
 * does not find where they were sent, and a locator naming lines the file does not have sends the
 * reader nowhere. A locator that is not a line address of this file is not asked about.
 *
 * @param item the source item carrying the quote and its locator
 * @param path the archive path of the source, as the entry writes it
 * @param file the archived file
 */
record QuoteLocation(CitedItem item, String path, Path file) {

    private static final String AND = " and ";

    private static final String COMMA = ", ";

    /**
     * Measures the quote of the item against the lines of the file.
     *
     * @param lines the lines of the archived file
     * @param quote the quote, collapsed as the lines are
     * @return what is wrong with the locator, absent when it leads to the quote or is not a line address
     */
    Optional<LocatorFault> fault(SourceLines lines, String quote) {
        return this.address()
            .flatMap(address -> this.problem(lines, quote, address))
            .flatMap(this::placed);
    }

    /**
     * Reads the locator of the item as a line address of the file.
     *
     * @return the address, absent when the locator is not a line address of this file
     */
    Optional<LineAddress> address() {
        List<String> names = List.of(this.path(), this.file().getFileName().toString());
        return this.item().locator().flatMap(written -> LineAddress.read(written, names));
    }

    private Optional<String> problem(SourceLines lines, String quote, LineAddress address) {
        String written = this.item().locator().orElseThrow().strip();
        if (!address.within(lines.count())) {
            String unit = lines.count() == 1 ? "line" : "lines";
            return Optional.of(
                "The locator \"%s\" names no lines of \"%s\", which has %d %s"
                    .formatted(written, this.path(), lines.count(), unit)
            );
        }
        return Optional.of(address)
            .filter(named -> !lines.carries(quote, named))
            .map(_ -> lines.occurrences(quote))
            .filter(found -> !found.isEmpty())
            .map(
                found -> "The quote is not on the lines the locator \"%s\" names in \"%s\", but on %s"
                    .formatted(written, this.path(), listed(found))
            );
    }

    private Optional<LocatorFault> placed(String message) {
        String written = this.item().locator().orElseThrow();
        int leading = written.length() - written.stripLeading().length();
        return this.item()
            .locatorOffset()
            .map(offset -> new LocatorFault(offset + leading, written.strip().length(), message));
    }

    private static String listed(List<LineAddress> found) {
        List<String> described = found.stream().map(LineAddress::described).toList();
        return described.size() == 1
            ? described.getFirst()
            : String.join(COMMA, described.subList(0, described.size() - 1)) + AND + described.getLast();
    }
}
