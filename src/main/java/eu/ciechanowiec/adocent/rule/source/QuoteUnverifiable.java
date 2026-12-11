package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Warns about a quote whose source no text can be read out of.
 *
 * <p>A page-described document whose rendered pages recognition reads nothing in, a container
 * adocent cannot open, a file whose bytes are not text: none of these is a source with a broken
 * quote, because no search ever ran. The author is told to open the source and read the quote out of it, and the run is
 * not
 * stopped, since nothing here says the claim is wrong.
 *
 * @param evidence the quotes of a document searched for in their sources, gathered once each
 */
record QuoteUnverifiable(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteUnverifiable");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence()
            .quotes(parsed)
            .stream()
            .filter(check -> check.outcome() == QuoteOutcome.UNREADABLE)
            .map(
                check -> check.found(
                    WordingCatalog.carried()
                        .formatted(SourceMessage.QUOTE_UNVERIFIABLE, parsed.document().language(), check.path())
                )
            ).toList();
    }
}
