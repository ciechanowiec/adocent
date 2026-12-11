package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.message.SourceActMessage;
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
        Optional<Worded> failure = this.limitation(locator, reading).or(
            () -> units.isEmpty() ? Optional.of(Worded.of(SourceActMessage.NO_ACT_BODY)) : Optional.empty()
        );
        Optional<Worded> message = failure.map(
            reason -> Worded.of(SourceActMessage.ACT_UNVERIFIABLE, written, this.location().path(), reason)
        ).or(() -> units.flatMap(act -> act.fault(locator.orElseThrow(), quote, written, this.location().path())));
        return message.map(this::placed);
    }

    private Optional<Worded> limitation(Optional<LegalLocator> locator, ReadText reading) {
        if (locator.isEmpty()) {
            return Optional.of(Worded.of(SourceActMessage.INCOMPLETE_LOCATOR));
        }
        return this.readable(reading);
    }

    private Optional<Worded> readable(ReadText reading) {
        if (!ActLocatorPolicy.supported(this.location().file())) {
            return Optional.of(Worded.of(SourceActMessage.UNSUPPORTED_FORMAT));
        }
        return reading.recognized() ? Optional.of(Worded.of(SourceActMessage.RECOGNIZED)) : Optional.empty();
    }

    private LocatorFault placed(Worded message) {
        CitedItem item = this.location().item();
        String written = item.locator().orElse("");
        int leading = written.length() - written.stripLeading().length();
        int offset = item.locatorOffset().map(start -> start + leading).orElse(item.offset());
        return new LocatorFault(offset, Math.max(1, written.strip().length()), message);
    }
}
