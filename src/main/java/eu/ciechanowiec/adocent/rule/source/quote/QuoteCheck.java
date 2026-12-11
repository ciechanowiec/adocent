package eu.ciechanowiec.adocent.rule.source.quote;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorFault;
import java.util.Optional;

/**
 * One quote of one archived source, and what came of searching that source for it.
 *
 * <p>The check is kept whole rather than turned into a finding straight away, because which rule
 * reports it is settled by the outcome, and the rules that can report it each want the same
 * two things from it: where the quote was written, and which file it was taken from.
 *
 * @param footnote the citation footnote the quote was written in
 * @param item     the source item of that footnote carrying the quote
 * @param path     the archive path of the source, as the entry writes it
 * @param outcome  what came of searching that source for the quote
 * @param fault    what is wrong with the locator of a quote found in a text file, when anything is
 */
public record QuoteCheck(
    CitedFootnote footnote, CitedItem item, String path, QuoteOutcome outcome, Optional<LocatorFault> fault
) {

    /**
     * Raises a finding placed at the reference the quoted item opens with.
     *
     * @param message what the rule objects to
     * @return the finding
     */
    public Finding found(String message) {
        return SourceReading.found(this.footnote(), this.item(), message);
    }

    /**
     * Raises a finding placed at the locator that does not lead to the quote.
     *
     * @param language the language the finding is worded in
     * @return the finding, or nothing when the locator leads to the quote or is not read
     */
    public Optional<Finding> misplaced(Language language) {
        return this.fault().map(
            found -> this.footnote().found(found.message().in(language), found.offset(), found.length())
        );
    }
}
