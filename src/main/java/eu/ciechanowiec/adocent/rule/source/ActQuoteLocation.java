package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.CitedItem;
import eu.ciechanowiec.adocent.notation.LegalLocator;
import java.util.Optional;

/**
 * A statutory quotation whose locator must be checked, including malformed or unsupported addresses.
 *
 * @param location the cited source and original locator position
 */
record ActQuoteLocation(QuoteLocation location) {

    Optional<LocatorFault> fault(Optional<ActUnits> units, ReadText reading, String quote) {
        String written = this.location().item().locator().orElse("").strip();
        Optional<LegalLocator> locator = LegalLocator.read(written);
        Optional<String> failure = this.limitation(locator, reading).or(
            () -> units.isEmpty()
                ? Optional.of("the archive supplies no readable act body with statutory boundaries") : Optional.empty()
        );
        Optional<String> message = failure.map(
            reason -> "The act locator \"%s\" cannot be verified in \"%s\": %s".formatted(
                written, this.location().path(), reason
            )
        ).or(() -> units.flatMap(act -> act.fault(locator.orElseThrow(), quote, written, this.location().path())));
        return message.map(this::placed);
    }

    private Optional<String> limitation(Optional<LegalLocator> locator, ReadText reading) {
        if (locator.isEmpty()) {
            return Optional.of(
                "write a complete statutory unit locator beginning with the act's outer unit, "
                    + "without an act abbreviation"
            );
        }
        return this.readable(reading);
    }

    private Optional<String> readable(ReadText reading) {
        if (!ActLocatorPolicy.supported(this.location().file())) {
            return Optional.of("unit locations require a PDF text layer, DOCX body or HTML text");
        }
        return reading.recognized()
            ? Optional.of("optical recognition does not establish reliable statutory unit boundaries")
            : Optional.empty();
    }

    private LocatorFault placed(String message) {
        CitedItem item = this.location().item();
        String written = item.locator().orElse("");
        int leading = written.length() - written.stripLeading().length();
        int offset = item.locatorOffset().map(start -> start + leading).orElse(item.offset());
        return new LocatorFault(offset, Math.max(1, written.strip().length()), message);
    }
}
